-- Script SQL de Estrutura do Banco de Dados, Triggers e Políticas RLS do Supabase para o App Otho

-- 1. Extensão para suporte a UUID (se necessário)
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

-- 2. Tabela Pública de Usuários (public.users)
CREATE TABLE IF NOT EXISTS public.users (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email VARCHAR(255) UNIQUE NOT NULL,
    name VARCHAR(255) NOT NULL,
    avatar_url TEXT,
    birth_date VARCHAR(50),
    profile_completed BOOLEAN DEFAULT FALSE,
    providers TEXT[] DEFAULT ARRAY['email'],
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

-- Permissões de acesso para as roles do Supabase
GRANT ALL ON TABLE public.users TO anon, authenticated, service_role, postgres;
GRANT ALL ON ALL SEQUENCES IN SCHEMA public TO anon, authenticated, service_role, postgres;

-- 3. Habilitar e configurar Row Level Security (RLS)
ALTER TABLE public.users ENABLE ROW LEVEL SECURITY;

-- Política RLS: Leitura (SELECT) - Apenas o próprio usuário ou service_role
DROP POLICY IF EXISTS "Users can view own profile" ON public.users;
CREATE POLICY "Users can view own profile" ON public.users
    FOR SELECT
    USING (
        (auth.uid() = id) OR (auth.role() = 'service_role')
    );

-- Política RLS: Inserção (INSERT) - Apenas o próprio usuário ou service_role
DROP POLICY IF EXISTS "Users can insert own profile" ON public.users;
CREATE POLICY "Users can insert own profile" ON public.users
    FOR INSERT
    WITH CHECK (
        (auth.uid() = id) OR (auth.role() = 'service_role')
    );

-- Política RLS: Atualização (UPDATE) - Apenas o próprio usuário ou service_role
DROP POLICY IF EXISTS "Users can update own profile" ON public.users;
CREATE POLICY "Users can update own profile" ON public.users
    FOR UPDATE
    USING (
        (auth.uid() = id) OR (auth.role() = 'service_role')
    )
    WITH CHECK (
        (auth.uid() = id) OR (auth.role() = 'service_role')
    );

-- 4. Função Trigger PostgreSQL para criação automática do perfil ao criar conta no Supabase Auth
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
  -- Extrair nome a partir dos dados do Google/Provedor ou do e-mail
  v_name := COALESCE(
    NEW.raw_user_metadata->>'full_name',
    NEW.raw_user_metadata->>'name',
    NEW.raw_user_metadata->>'given_name',
    split_part(NEW.email, '@', 1)
  );

  -- Extrair URL da foto de perfil do Google se disponível
  v_avatar_url := COALESCE(
    NEW.raw_user_metadata->>'avatar_url',
    NEW.raw_user_metadata->>'picture'
  );

  -- Extrair o provedor (Google, email, etc.)
  v_provider := COALESCE(
    NEW.raw_app_meta_data->>'provider',
    NEW.app_metadata->>'provider',
    'google'
  );

  v_providers := ARRAY[v_provider];

  -- Inserir perfil vinculado exatamente ao UUID de auth.users.id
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

-- 5. Trigger associada à tabela auth.users (executa após inserção de novo usuário no Auth)
DROP TRIGGER IF EXISTS on_auth_user_created ON auth.users;
CREATE TRIGGER on_auth_user_created
  AFTER INSERT ON auth.users
  FOR EACH ROW
  EXECUTE FUNCTION public.handle_new_user();

-- 6. Backfill: Sincronização retroativa de usuários existentes no Authentication sem perfil criado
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

-- 7. Trigger de atualização automática do campo updated_at
CREATE OR REPLACE FUNCTION update_updated_at_column()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = CURRENT_TIMESTAMP;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS update_users_updated_at ON public.users;
CREATE TRIGGER update_users_updated_at
    BEFORE UPDATE ON public.users
    FOR EACH ROW
    EXECUTE FUNCTION update_updated_at_column();
