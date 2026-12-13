-- =====================================================================
-- Comunidade Alerta (PDM - UBI)
-- Esquema da base de dados Supabase (PostgreSQL + Storage)
-- Executar no SQL Editor do projeto Supabase
-- =====================================================================

-- 1. Tabela de Perfis Públicos (sem palavras-passe; autenticação gerida por Supabase Auth)
CREATE TABLE IF NOT EXISTS public.profiles (
    id TEXT PRIMARY KEY,
    name TEXT NOT NULL,
    email TEXT UNIQUE NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT timezone('utc'::text, now()) NOT NULL
);

-- 2. Tabela de Ocorrências
CREATE TABLE IF NOT EXISTS public.occurrences (
    id TEXT PRIMARY KEY,
    title TEXT NOT NULL,
    category TEXT NOT NULL,
    description TEXT,
    latitude DOUBLE PRECISION NOT NULL,
    longitude DOUBLE PRECISION NOT NULL,
    address TEXT,
    photo_url TEXT,
    status TEXT DEFAULT 'Ativo' NOT NULL,
    upvotes INT DEFAULT 1 NOT NULL,
    downvotes INT DEFAULT 0 NOT NULL,
    timestamp BIGINT NOT NULL,
    author_name TEXT,
    author_email TEXT,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT timezone('utc'::text, now()) NOT NULL
);

-- 3. Tabela de Comentários
CREATE TABLE IF NOT EXISTS public.comments (
    id TEXT PRIMARY KEY,
    occurrence_id TEXT REFERENCES public.occurrences(id) ON DELETE CASCADE,
    author_name TEXT NOT NULL,
    author_role TEXT,
    text TEXT NOT NULL,
    timestamp BIGINT NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT timezone('utc'::text, now()) NOT NULL
);

-- 4. Tabela de Votos (1 = Persiste / Upvote, -1 = Resolvido / Downvote)
CREATE TABLE IF NOT EXISTS public.votes (
    id TEXT PRIMARY KEY,
    user_id TEXT NOT NULL,
    occurrence_id TEXT REFERENCES public.occurrences(id) ON DELETE CASCADE,
    vote_type INT NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT timezone('utc'::text, now()) NOT NULL
);

-- 5. Bucket público de armazenamento de fotografias
INSERT INTO storage.buckets (id, name, public)
VALUES ('photos', 'photos', true)
ON CONFLICT (id) DO NOTHING;
