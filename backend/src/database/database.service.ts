import { Injectable, Logger, OnModuleDestroy, OnModuleInit } from '@nestjs/common';
import { Pool } from 'pg';

@Injectable()
export class DatabaseService implements OnModuleInit, OnModuleDestroy {
  private readonly logger = new Logger(DatabaseService.name);
  private pool: Pool;

  async onModuleInit() {
    const connectionString = process.env.DATABASE_URL;
    if (!connectionString) {
      this.logger.warn('DATABASE_URL não está configurada. O banco de dados PostgreSQL não será conectado.');
      return;
    }

    try {
      this.pool = new Pool({
        connectionString,
        ssl: {
          rejectUnauthorized: false, // Necessário para PostgreSQL no Render
        },
      });

      const client = await this.pool.connect();
      this.logger.log('Conexão bem-sucedida com o PostgreSQL no Render!');

      // Executar migrações automáticas e seguras das tabelas do Otho
      await client.query(`
        CREATE TABLE IF NOT EXISTS library_files (
          id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
          user_id VARCHAR(255) NOT NULL,
          folder_id VARCHAR(255),
          file_name VARCHAR(255) NOT NULL,
          file_type VARCHAR(100) NOT NULL,
          file_size BIGINT DEFAULT 0,
          file_url TEXT NOT NULL,
          object_key TEXT NOT NULL,
          badge_text VARCHAR(100),
          created_at TIMESTAMP WITH TIME ZONE DEFAULT NOW()
        );
      `);
      await client.query(`
        CREATE TABLE IF NOT EXISTS user_subscriptions (
          id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
          user_email VARCHAR(255) NOT NULL UNIQUE,
          plan_name VARCHAR(100) NOT NULL DEFAULT 'Otho Essencial',
          status VARCHAR(50) NOT NULL DEFAULT 'active',
          monthly_price NUMERIC(10, 2) NOT NULL DEFAULT 49.90,
          periodicity VARCHAR(50) NOT NULL DEFAULT 'Mensal',
          next_billing_date TIMESTAMP WITH TIME ZONE DEFAULT (NOW() + INTERVAL '1 month'),
          usage_percentage INT DEFAULT 0,
          cancellation_date TIMESTAMP WITH TIME ZONE,
          created_at TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
          updated_at TIMESTAMP WITH TIME ZONE DEFAULT NOW()
        );
      `);
      await client.query(`
        CREATE TABLE IF NOT EXISTS users (
          id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
          email VARCHAR(255) UNIQUE NOT NULL,
          name VARCHAR(255) NOT NULL,
          avatar_url TEXT,
          birth_date VARCHAR(50),
          profile_completed BOOLEAN DEFAULT FALSE,
          providers TEXT[] DEFAULT ARRAY['email'],
          created_at TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
          updated_at TIMESTAMP WITH TIME ZONE DEFAULT NOW()
        );
      `);
      await client.query(`ALTER TABLE users ADD COLUMN IF NOT EXISTS birth_date VARCHAR(50);`);
      await client.query(`ALTER TABLE users ADD COLUMN IF NOT EXISTS avatar_url TEXT;`);
      await client.query(`ALTER TABLE users ADD COLUMN IF NOT EXISTS profile_completed BOOLEAN DEFAULT FALSE;`);
      await client.query(`ALTER TABLE users ADD COLUMN IF NOT EXISTS providers TEXT[] DEFAULT ARRAY['google'];`);

      // Migração de ID inteiro/serial para UUID se necessário
      await client.query(`
        DO $$
        BEGIN
          IF EXISTS (
            SELECT 1 FROM information_schema.columns
            WHERE table_schema = 'public' AND table_name = 'users' AND column_name = 'id' AND data_type IN ('integer', 'bigint', 'smallint', 'numeric')
          ) THEN
            ALTER TABLE public.users ADD COLUMN IF NOT EXISTS uuid_id UUID DEFAULT gen_random_uuid();
            UPDATE public.users pu SET uuid_id = gen_random_uuid() WHERE uuid_id IS NULL;
            ALTER TABLE public.users DROP CONSTRAINT IF EXISTS users_pkey CASCADE;
            ALTER TABLE public.users DROP COLUMN id;
            ALTER TABLE public.users RENAME COLUMN uuid_id TO id;
            ALTER TABLE public.users ADD PRIMARY KEY (id);
          END IF;
        EXCEPTION WHEN others THEN
          -- ignora se já for uuid
        END $$;
      `);
      await client.query(`NOTIFY pgrst, 'reload schema';`).catch(() => {});

      // Grant permissions to anon, authenticated, service_role and postgres roles
      await client.query(`GRANT ALL ON TABLE public.users TO anon, authenticated, service_role, postgres;`).catch(() => {});
      await client.query(`GRANT ALL ON TABLE public.library_files TO anon, authenticated, service_role, postgres;`).catch(() => {});
      await client.query(`GRANT ALL ON TABLE public.user_subscriptions TO anon, authenticated, service_role, postgres;`).catch(() => {});
      await client.query(`GRANT ALL ON ALL SEQUENCES IN SCHEMA public TO anon, authenticated, service_role, postgres;`).catch(() => {});

      // Configure Row Level Security (RLS) on public.users
      await client.query(`ALTER TABLE public.users ENABLE ROW LEVEL SECURITY;`).catch(() => {});
      await client.query(`
        DROP POLICY IF EXISTS "Users can view own profile" ON public.users;
        CREATE POLICY "Users can view own profile" ON public.users
          FOR SELECT
          USING (
            (auth.uid() = id) OR (auth.role() = 'service_role')
          );
      `).catch(() => {});
      await client.query(`
        DROP POLICY IF EXISTS "Users can insert own profile" ON public.users;
        CREATE POLICY "Users can insert own profile" ON public.users
          FOR INSERT
          WITH CHECK (
            (auth.uid() = id) OR (auth.role() = 'service_role')
          );
      `).catch(() => {});
      await client.query(`
        DROP POLICY IF EXISTS "Users can update own profile" ON public.users;
        CREATE POLICY "Users can update own profile" ON public.users
          FOR UPDATE
          USING (
            (auth.uid() = id) OR (auth.role() = 'service_role')
          )
          WITH CHECK (
            (auth.uid() = id) OR (auth.role() = 'service_role')
          );
      `).catch(() => {});

      // Trigger function to automatically create profile in public.users upon account creation in auth.users
      await client.query(`
        CREATE OR REPLACE FUNCTION public.handle_new_user()
        RETURNS TRIGGER
        SECURITY DEFINER
        SET search_path = public, auth
        LANGUAGE plpgsql
        AS $$
        DECLARE
          v_name TEXT;
          v_avatar_url TEXT;
          v_provider TEXT;
          v_providers TEXT[];
        BEGIN
          v_name := COALESCE(
            NEW.raw_user_metadata->>'full_name',
            NEW.raw_user_metadata->>'name',
            NEW.raw_user_metadata->>'given_name',
            split_part(NEW.email, '@', 1)
          );

          v_avatar_url := COALESCE(
            NEW.raw_user_metadata->>'avatar_url',
            NEW.raw_user_metadata->>'picture'
          );

          v_provider := COALESCE(
            NEW.raw_app_meta_data->>'provider',
            NEW.app_metadata->>'provider',
            'google'
          );

          v_providers := ARRAY[v_provider];

          INSERT INTO public.users (
            id,
            email,
            name,
            avatar_url,
            birth_date,
            profile_completed,
            providers,
            created_at,
            updated_at
          )
          VALUES (
            NEW.id,
            LOWER(NEW.email),
            v_name,
            v_avatar_url,
            NULL,
            FALSE,
            v_providers,
            COALESCE(NEW.created_at, NOW()),
            NOW()
          )
          ON CONFLICT (email) DO UPDATE
          SET
            id = EXCLUDED.id,
            name = CASE
              WHEN public.users.name IS NULL OR public.users.name = '' OR public.users.name = split_part(EXCLUDED.email, '@', 1)
              THEN EXCLUDED.name
              ELSE public.users.name
            END,
            avatar_url = COALESCE(public.users.avatar_url, EXCLUDED.avatar_url),
            providers = CASE
              WHEN NOT (EXCLUDED.providers[1] = ANY(public.users.providers))
              THEN array_append(public.users.providers, EXCLUDED.providers[1])
              ELSE public.users.providers
            END,
            updated_at = NOW();

          RETURN NEW;
        END;
        $$;
      `).catch(() => {});

      // Attach trigger to auth.users after insert
      await client.query(`
        DROP TRIGGER IF EXISTS on_auth_user_created ON auth.users;
        CREATE TRIGGER on_auth_user_created
          AFTER INSERT ON auth.users
          FOR EACH ROW
          EXECUTE FUNCTION public.handle_new_user();
      `).catch(() => {});

      // Function set_user_google_provider
      await client.query(`
        CREATE OR REPLACE FUNCTION public.set_user_google_provider(
          p_email TEXT,
          p_name TEXT,
          p_avatar_url TEXT
        )
        RETURNS VOID
        LANGUAGE plpgsql
        SECURITY DEFINER
        AS $$
        BEGIN
          UPDATE public.users
          SET
            name = CASE WHEN (name IS NULL OR name = '' OR name = split_part(p_email, '@', 1)) THEN COALESCE(p_name, name) ELSE name END,
            avatar_url = COALESCE(p_avatar_url, avatar_url),
            providers = CASE
              WHEN NOT ('google' = ANY(providers)) THEN array_append(providers, 'google')
              ELSE providers
            END,
            updated_at = NOW()
          WHERE LOWER(email) = LOWER(p_email);
        END;
        $$;
      `).catch(() => {});

      // Function SECURITY DEFINER upsert_user_profile para garantir persistencia sem bloqueio RLS
      await client.query(`
        CREATE OR REPLACE FUNCTION public.upsert_user_profile(
          p_id UUID,
          p_email TEXT,
          p_name TEXT,
          p_avatar_url TEXT DEFAULT NULL,
          p_birth_date TEXT DEFAULT NULL,
          p_profile_completed BOOLEAN DEFAULT FALSE,
          p_providers TEXT[] DEFAULT ARRAY['google']
        )
        RETURNS public.users
        LANGUAGE plpgsql
        SECURITY DEFINER
        SET search_path = public, auth
        AS $$
        DECLARE
          v_user public.users;
          v_clean_email TEXT;
          v_clean_name TEXT;
          v_existing public.users;
          v_final_birth TEXT;
          v_final_avatar TEXT;
          v_final_providers TEXT[];
        BEGIN
          v_clean_email := LOWER(TRIM(p_email));

          SELECT * INTO v_existing FROM public.users
          WHERE (id = p_id AND p_id IS NOT NULL) OR LOWER(email) = v_clean_email
          LIMIT 1;

          v_clean_name := CASE
            WHEN p_name IS NOT NULL AND TRIM(p_name) <> '' AND TRIM(p_name) <> 'Usuário Google' THEN TRIM(p_name)
            WHEN v_existing.name IS NOT NULL AND TRIM(v_existing.name) <> '' THEN v_existing.name
            ELSE split_part(v_clean_email, '@', 1)
          END;

          v_final_birth := CASE
            WHEN p_birth_date IS NOT NULL AND TRIM(p_birth_date) <> '' AND TRIM(p_birth_date) <> 'null' THEN TRIM(p_birth_date)
            WHEN v_existing.birth_date IS NOT NULL AND TRIM(v_existing.birth_date) <> '' AND TRIM(v_existing.birth_date) <> 'null' THEN v_existing.birth_date
            ELSE NULL
          END;

          v_final_avatar := COALESCE(p_avatar_url, v_existing.avatar_url);

          IF v_existing.providers IS NOT NULL THEN
            v_final_providers := ARRAY(SELECT DISTINCT unnest(v_existing.providers || p_providers));
          ELSE
            v_final_providers := p_providers;
          END IF;

          IF v_existing.id IS NOT NULL THEN
            UPDATE public.users
            SET
              id = COALESCE(p_id, v_existing.id),
              email = v_clean_email,
              name = v_clean_name,
              avatar_url = v_final_avatar,
              birth_date = v_final_birth,
              profile_completed = (v_final_birth IS NOT NULL AND TRIM(v_final_birth) <> '' AND TRIM(v_final_birth) <> 'null'),
              providers = v_final_providers,
              updated_at = NOW()
            WHERE id = v_existing.id
            RETURNING * INTO v_user;
          ELSE
            INSERT INTO public.users (
              id,
              email,
              name,
              avatar_url,
              birth_date,
              profile_completed,
              providers,
              created_at,
              updated_at
            )
            VALUES (
              COALESCE(p_id, gen_random_uuid()),
              v_clean_email,
              v_clean_name,
              v_final_avatar,
              v_final_birth,
              (v_final_birth IS NOT NULL AND TRIM(v_final_birth) <> '' AND TRIM(v_final_birth) <> 'null'),
              v_final_providers,
              NOW(),
              NOW()
            )
            RETURNING * INTO v_user;
          END IF;

          RETURN v_user;
        END;
        $$;
        GRANT EXECUTE ON FUNCTION public.upsert_user_profile TO anon, authenticated, service_role, postgres;
      `).catch((e) => {
        this.logger.warn('Aviso ao criar funcao upsert_user_profile:', e.message);
      });

      // Backfill existing auth.users into public.users without profile
      await client.query(`
        INSERT INTO public.users (id, email, name, avatar_url, birth_date, profile_completed, providers, created_at, updated_at)
        SELECT
          u.id,
          LOWER(u.email),
          COALESCE(u.raw_user_metadata->>'full_name', u.raw_user_metadata->>'name', split_part(u.email, '@', 1)),
          COALESCE(u.raw_user_metadata->>'avatar_url', u.raw_user_metadata->>'picture'),
          NULL,
          FALSE,
          ARRAY[COALESCE(u.raw_app_meta_data->>'provider', u.app_metadata->>'provider', 'google')],
          COALESCE(u.created_at, NOW()),
          NOW()
        FROM auth.users u
        ON CONFLICT (email) DO UPDATE
        SET
          id = EXCLUDED.id,
          name = CASE
            WHEN public.users.name IS NULL OR public.users.name = '' OR public.users.name = split_part(public.users.email, '@', 1)
            THEN EXCLUDED.name
            ELSE public.users.name
          END,
          avatar_url = COALESCE(public.users.avatar_url, EXCLUDED.avatar_url),
          updated_at = NOW();
      `).catch(() => {});

      await client.query(`ALTER TABLE library_files ADD COLUMN IF NOT EXISTS file_url TEXT;`);
      await client.query(`ALTER TABLE library_files ADD COLUMN IF NOT EXISTS object_key TEXT;`);
      await client.query(`ALTER TABLE library_files ADD COLUMN IF NOT EXISTS folder_id VARCHAR(255);`);
      await client.query(`ALTER TABLE library_files ADD COLUMN IF NOT EXISTS badge_text VARCHAR(100);`);
      await client.query(`ALTER TABLE library_files ADD COLUMN IF NOT EXISTS file_size BIGINT DEFAULT 0;`);
      await client.query(`ALTER TABLE library_files ADD COLUMN IF NOT EXISTS file_type VARCHAR(100);`);
      await client.query(`ALTER TABLE library_files ADD COLUMN IF NOT EXISTS file_name VARCHAR(255);`);
      await client.query(`ALTER TABLE chat_messages ADD COLUMN IF NOT EXISTS image_url TEXT;`);
      await client.query(`NOTIFY pgrst, 'reload schema';`).catch(() => {});
      this.logger.log('Migrações de banco de dados executadas com sucesso.');

      client.release();
    } catch (error) {
      this.logger.error('Erro ao conectar ao PostgreSQL:', error);
    }
  }

  async onModuleDestroy() {
    if (this.pool) {
      await this.pool.end();
      this.logger.log('Pool de conexões do PostgreSQL encerrado.');
    }
  }

  async query(text: string, params?: any[]) {
    if (!this.pool) {
      throw new Error('Database pool não está inicializado.');
    }
    return this.pool.query(text, params);
  }
}
