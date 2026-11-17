-- =====================================================================
-- App Nevera · esquema de base de datos para Supabase
--
-- Cómo usarlo:
--   1. Supabase > tu proyecto > SQL Editor > New query
--   2. Pega TODO este archivo y pulsa "Run".
--   3. (Opcional) ejecuta después supabase/seed_demo.sql para tener datos de ejemplo.
--
-- Es seguro ejecutarlo varias veces.
-- =====================================================================

-- ---------- Alimentos de la nevera ----------
create table if not exists public.alimentos (
    id               uuid primary key default gen_random_uuid(),
    nombre           text        not null,
    codigo_barras    text        not null default '',
    categoria        text        not null default 'OTROS',
    fecha_caducidad  date        not null,
    fecha_registro   date        not null default current_date,
    imagen_url       text,
    cantidad         text        not null default '1 ud',
    created_at       timestamptz not null default now()
);

create index if not exists alimentos_fecha_caducidad_idx
    on public.alimentos (fecha_caducidad);

-- ---------- Lista de la compra ("Agotado · Comprar") ----------
create table if not exists public.lista_compra (
    id          uuid primary key default gen_random_uuid(),
    nombre      text        not null,
    nota        text        not null default '',
    marcado     boolean     not null default false,
    created_at  timestamptz not null default now()
);

-- ---------- Seguridad (Row Level Security) ----------
-- La app todavía no tiene inicio de sesión, así que se permite el acceso con la
-- clave pública (rol "anon"). IMPORTANTE: quien tenga esa clave podría leer y
-- modificar estas tablas. Vale para un prototipo personal; antes de publicar la
-- app hay que añadir Supabase Auth y una columna user_id con políticas por usuario.
alter table public.alimentos    enable row level security;
alter table public.lista_compra enable row level security;

drop policy if exists "acceso_anon_alimentos" on public.alimentos;
create policy "acceso_anon_alimentos" on public.alimentos
    for all to anon using (true) with check (true);

drop policy if exists "acceso_anon_lista_compra" on public.lista_compra;
create policy "acceso_anon_lista_compra" on public.lista_compra
    for all to anon using (true) with check (true);

-- Usuarios con login (Supabase Auth): sus peticiones llevan el rol `authenticated`.
drop policy if exists "acceso_auth_alimentos" on public.alimentos;
create policy "acceso_auth_alimentos" on public.alimentos
    for all to authenticated using (true) with check (true);

drop policy if exists "acceso_auth_lista_compra" on public.lista_compra;
create policy "acceso_auth_lista_compra" on public.lista_compra
    for all to authenticated using (true) with check (true);

-- ---------- Sin gluten (ejecutar si la tabla ya existía) ----------
alter table public.alimentos add column if not exists sin_gluten boolean not null default false;
