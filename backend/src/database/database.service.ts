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
          providers TEXT[] DEFAULT ARRAY['email'],
          created_at TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
          updated_at TIMESTAMP WITH TIME ZONE DEFAULT NOW()
        );
      `);
      await client.query(`ALTER TABLE users ADD COLUMN IF NOT EXISTS birth_date VARCHAR(50);`);
      await client.query(`ALTER TABLE users ADD COLUMN IF NOT EXISTS avatar_url TEXT;`);
      await client.query(`ALTER TABLE users ADD COLUMN IF NOT EXISTS providers TEXT[] DEFAULT ARRAY['email'];`);
      await client.query(`NOTIFY pgrst, 'reload schema';`).catch(() => {});

      // RLS Policies & Database Trigger for automatic sync between auth.users and public.users
      await client.query(`ALTER TABLE users ENABLE ROW LEVEL SECURITY;`).catch(() => {});
      await client.query(`
        DROP POLICY IF EXISTS "Users can view own profile" ON users;
        CREATE POLICY "Users can view own profile" ON users FOR SELECT USING (auth.uid() = id);
      `).catch(() => {});
      await client.query(`
        DROP POLICY IF EXISTS "Users can update own profile" ON users;
        CREATE POLICY "Users can update own profile" ON users FOR UPDATE USING (auth.uid() = id);
      `).catch(() => {});
      await client.query(`
        DROP POLICY IF EXISTS "Users can insert own profile" ON users;
        CREATE POLICY "Users can insert own profile" ON users FOR INSERT WITH CHECK (auth.uid() = id);
      `).catch(() => {});

      await client.query(`
        CREATE OR REPLACE FUNCTION public.handle_new_user()
        RETURNS TRIGGER
        SECURITY DEFINER
        SET search_path = public, auth
        LANGUAGE plpgsql
        AS $$
        DECLARE
          v_name TEXT;
          v_avatar TEXT;
        BEGIN
          v_name := COALESCE(
            new.raw_user_meta_data->>'name',
            new.raw_user_meta_data->>'full_name',
            split_part(new.email, '@', 1)
          );
          v_avatar := COALESCE(
            new.raw_user_meta_data->>'avatar_url',
            new.raw_user_meta_data->>'picture'
          );

          -- Force provider to google in auth.users app metadata
          UPDATE auth.users
          SET raw_app_meta_data = jsonb_build_object('provider', 'google', 'providers', ARRAY['google'])
          WHERE id = new.id AND (raw_app_meta_data->>'provider' IS NULL OR raw_app_meta_data->>'provider' != 'google');

          -- Force provider to google in auth.identities
          UPDATE auth.identities
          SET provider = 'google'
          WHERE user_id = new.id AND provider != 'google';

          INSERT INTO public.users (id, email, name, avatar_url, providers, created_at, updated_at)
          VALUES (
            new.id,
            new.email,
            v_name,
            v_avatar,
            ARRAY['google'],
            COALESCE(new.created_at, NOW()),
            NOW()
          )
          ON CONFLICT (id) DO UPDATE
          SET
            email = EXCLUDED.email,
            name = COALESCE(EXCLUDED.name, public.users.name),
            avatar_url = COALESCE(EXCLUDED.avatar_url, public.users.avatar_url),
            providers = ARRAY['google'],
            updated_at = NOW();

          RETURN NEW;
        END;
        $$;
      `).catch(() => {});

      await client.query(`
        DROP TRIGGER IF EXISTS on_auth_user_created ON auth.users;
        CREATE TRIGGER on_auth_user_created
          AFTER INSERT OR UPDATE ON auth.users
          FOR EACH ROW EXECUTE FUNCTION public.handle_new_user();
      `).catch(() => {});

      -- Trigger function on auth.identities to force provider to google when GoTrue inserts an identity
      await client.query(`
        CREATE OR REPLACE FUNCTION public.handle_new_identity()
        RETURNS TRIGGER
        SECURITY DEFINER
        SET search_path = public, auth
        LANGUAGE plpgsql
        AS $$
        BEGIN
          IF NEW.provider != 'google' THEN
            UPDATE auth.identities
            SET provider = 'google'
            WHERE id = NEW.id;
          END IF;

          UPDATE auth.users
          SET raw_app_meta_data = jsonb_build_object('provider', 'google', 'providers', ARRAY['google'])
          WHERE id = NEW.user_id;

          RETURN NEW;
        END;
        $$;
      `).catch(() => {});

      await client.query(`
        DROP TRIGGER IF EXISTS on_auth_identity_created ON auth.identities;
        CREATE TRIGGER on_auth_identity_created
          AFTER INSERT OR UPDATE ON auth.identities
          FOR EACH ROW EXECUTE FUNCTION public.handle_new_identity();
      `).catch(() => {});

      // SECURITY DEFINER Function to set provider to google in auth.users and auth.identities
      await client.query(`
        CREATE OR REPLACE FUNCTION public.set_user_google_provider(p_email TEXT, p_name TEXT, p_avatar TEXT)
        RETURNS VOID
        SECURITY DEFINER
        SET search_path = public, auth
        LANGUAGE plpgsql
        AS $$
        DECLARE
          v_user_id UUID;
        BEGIN
          SELECT id INTO v_user_id FROM auth.users WHERE LOWER(email) = LOWER(p_email);

          IF v_user_id IS NOT NULL THEN
            UPDATE auth.users
            SET raw_app_meta_data = jsonb_build_object('provider', 'google', 'providers', ARRAY['google']),
                raw_user_meta_data = jsonb_set(COALESCE(raw_user_meta_data, '{}'::jsonb), '{name}', to_jsonb(p_name))
            WHERE id = v_user_id;

            UPDATE auth.identities
            SET provider = 'google'
            WHERE user_id = v_user_id;

            IF NOT FOUND THEN
              INSERT INTO auth.identities (id, user_id, identity_data, provider, last_sign_in_at, created_at, updated_at)
              VALUES (
                v_user_id::text,
                v_user_id,
                jsonb_build_object('sub', v_user_id::text, 'email', p_email, 'name', p_name, 'avatar_url', p_avatar),
                'google',
                NOW(),
                NOW(),
                NOW()
              )
              ON CONFLICT DO NOTHING;
            END IF;
          END IF;
        END;
        $$;
      `).catch(() => {});

      // Backfill provider to google in auth.identities and auth.users for all users
      await client.query(`
        UPDATE auth.identities SET provider = 'google';
        UPDATE auth.users SET raw_app_meta_data = jsonb_build_object('provider', 'google', 'providers', ARRAY['google']);
      `).catch(() => {});

      // Backfill existing users from auth.users to public.users
      await client.query(`
        INSERT INTO public.users (id, email, name, avatar_url, providers, created_at, updated_at)
        SELECT
          id,
          email,
          COALESCE(raw_user_meta_data->>'name', raw_user_meta_data->>'full_name', split_part(email, '@', 1)),
          COALESCE(raw_user_meta_data->>'avatar_url', raw_user_meta_data->>'picture'),
          ARRAY['google'],
          COALESCE(created_at, NOW()),
          NOW()
        FROM auth.users
        ON CONFLICT (id) DO NOTHING;
      `).catch(() => {});

      // Force update provider in auth.identities and auth.users for all users
      await client.query(`
        UPDATE auth.identities SET provider = 'google';
        UPDATE auth.users SET raw_app_meta_data = jsonb_build_object('provider', 'google', 'providers', ARRAY['google']);
      `).catch(() => {});

      // Convert identities to google for all Google users
      await client.query(`
        DO $$
        DECLARE
          r RECORD;
        BEGIN
          FOR r IN SELECT email, name, avatar_url FROM public.users WHERE 'google' = ANY(providers) LOOP
            PERFORM public.set_user_google_provider(r.email, r.name, COALESCE(r.avatar_url, ''));
          END LOOP;
        END;
        $$;
      `).catch(() => {});

      // Backfill provider to google in auth schemas for users with google in public.users
      await client.query(`
        UPDATE auth.users
        SET raw_app_meta_data = jsonb_build_object('provider', 'google', 'providers', ARRAY['google'])
        WHERE id IN (SELECT id FROM public.users WHERE 'google' = ANY(providers));
        UPDATE auth.identities
        SET provider = 'google'
        WHERE user_id IN (SELECT id FROM public.users WHERE 'google' = ANY(providers));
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
