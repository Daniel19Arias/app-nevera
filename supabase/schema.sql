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
-- Cada fila pertenece a un usuario de Supabase Auth (user_id). Las políticas solo
-- dejan ver y modificar las filas propias, y el rol "anon" (la clave pública que
-- va dentro de la app) ya no tiene acceso a estas tablas.
-- user_id se rellena solo con el usuario de la sesión (auth.uid()) al insertar.
alter table public.alimentos    add column if not exists user_id uuid default auth.uid() references auth.users (id) on delete cascade;
alter table public.lista_compra add column if not exists user_id uuid default auth.uid() references auth.users (id) on delete cascade;

create index if not exists alimentos_user_id_idx    on public.alimentos (user_id);
create index if not exists lista_compra_user_id_idx on public.lista_compra (user_id);

alter table public.alimentos    enable row level security;
alter table public.lista_compra enable row level security;

-- Políticas antiguas (acceso abierto) fuera.
drop policy if exists "acceso_anon_alimentos"    on public.alimentos;
drop policy if exists "acceso_anon_lista_compra" on public.lista_compra;
drop policy if exists "acceso_auth_alimentos"    on public.alimentos;
drop policy if exists "acceso_auth_lista_compra" on public.lista_compra;

drop policy if exists "alimentos_propios" on public.alimentos;
create policy "alimentos_propios" on public.alimentos
    for all to authenticated
    using (user_id = (select auth.uid()))
    with check (user_id = (select auth.uid()));

drop policy if exists "lista_compra_propia" on public.lista_compra;
create policy "lista_compra_propia" on public.lista_compra
    for all to authenticated
    using (user_id = (select auth.uid()))
    with check (user_id = (select auth.uid()));

-- Filas que ya existían antes de añadir user_id: quedan ocultas por RLS hasta que
-- se asignen. Ejecuta esto UNA vez, con tu email (descomenta las líneas):
--   update public.alimentos    set user_id = (select id from auth.users where email = 'TU_EMAIL') where user_id is null;
--   update public.lista_compra set user_id = (select id from auth.users where email = 'TU_EMAIL') where user_id is null;

-- ---------- Sin gluten (ejecutar si la tabla ya existía) ----------
alter table public.alimentos add column if not exists sin_gluten boolean not null default false;
