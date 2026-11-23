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
-- Cuántas unidades hay que comprar de cada artículo
alter table public.lista_compra add column if not exists cantidad integer not null default 1 check (cantidad between 1 and 99);
alter table public.lista_compra add column if not exists user_id uuid default auth.uid() references auth.users (id) on delete cascade;

create index if not exists alimentos_user_id_idx    on public.alimentos (user_id);
create index if not exists lista_compra_user_id_idx on public.lista_compra (user_id);

-- true cuando la caducidad se leyó del envase (o el usuario confirmó que es correcta);
-- false = fecha estimada por categoría. Sirve para la lista "Sin fecha leída".
alter table public.alimentos add column if not exists fecha_leida boolean not null default false;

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

-- ---------- Avisos de caducidad (columnas de control) ----------
alter table public.alimentos add column if not exists notificado_4d boolean default false;
alter table public.alimentos add column if not exists notificado_2d boolean default false;

-- ---------- Gastos e informe mensual ----------
create table if not exists public.gastos (
    id          uuid primary key default gen_random_uuid(),
    user_id     uuid not null default auth.uid() references auth.users (id),
    fecha       date not null default current_date,
    total       numeric not null check (total >= 0),
    created_at  timestamptz not null default now()
);
create index if not exists gastos_user_fecha_idx on public.gastos (user_id, fecha);

create table if not exists public.compras_lineas (
    id          uuid primary key default gen_random_uuid(),
    user_id     uuid not null default auth.uid() references auth.users (id),
    fecha       date not null,
    nombre      text not null,
    unidades    integer not null default 1 check (unidades > 0),
    importe     numeric not null check (importe >= 0),
    created_at  timestamptz not null default now()
);
create index if not exists compras_lineas_fecha_idx on public.compras_lineas (fecha);

-- Cada línea queda ligada al gasto (ticket) del que viene: al quitar el gasto se quitan sus líneas
-- y dejan de contar en "más comprado", subidas de precio y gasto por categoría.
-- Nullable: las líneas anteriores, o de un ticket guardado sin total, no tienen gasto.
alter table public.compras_lineas
    add column if not exists gasto_id uuid references public.gastos (id) on delete cascade;
create index if not exists compras_lineas_gasto_idx on public.compras_lineas (gasto_id);

alter table public.gastos         enable row level security;
alter table public.compras_lineas enable row level security;

drop policy if exists "gastos_propios" on public.gastos;
create policy "gastos_propios" on public.gastos
    for all to authenticated
    using (user_id = (select auth.uid()))
    with check (user_id = (select auth.uid()));

drop policy if exists "compras_lineas_propias" on public.compras_lineas;
create policy "compras_lineas_propias" on public.compras_lineas
    for all to authenticated
    using (user_id = (select auth.uid()))
    with check (user_id = (select auth.uid()));

-- ---------- Notificaciones push ----------
-- Sin políticas a propósito: solo se escribe con registrar_token() y solo lee la función edge.
create table if not exists public.device_tokens (
    token       text primary key,
    created_at  timestamptz default now()
);
alter table public.device_tokens enable row level security;

create or replace function public.registrar_token(t text)
returns void language sql security definer set search_path to 'public' as $$
    insert into public.device_tokens (token) values (t) on conflict do nothing
$$;
-- Solo usuarios con sesión pueden registrar tokens (la app lo hace tras iniciar sesión).
revoke execute on function public.registrar_token(text) from public, anon;
grant  execute on function public.registrar_token(text) to authenticated;

-- Al cerrar sesión la app da de baja su token para no seguir recibiendo avisos.
create or replace function public.borrar_token(t text)
returns void language sql security definer set search_path to 'public' as $$
    delete from public.device_tokens where token = t
$$;
revoke execute on function public.borrar_token(text) from public, anon;
grant  execute on function public.borrar_token(text) to authenticated;

-- Clave privada (p. ej. 'informe_clave'). Sin políticas: no es accesible desde la API.
create table if not exists public.config_privada (
    clave  text primary key,
    valor  text not null
);
alter table public.config_privada enable row level security;
-- insert into public.config_privada (clave, valor) values ('informe_clave', 'CLAVE_LARGA_ALEATORIA');

create or replace function public.texto_informe_mensual(p_fecha date default current_date)
returns text language sql stable security definer set search_path to 'public' as $$
  with m as (select date_trunc('month', p_fecha)::date as ini),
  act as (
    select coalesce(sum(g.total), 0) as t, count(*) as n
    from public.gastos g, m
    where g.fecha >= m.ini and g.fecha < (m.ini + interval '1 month')
  ),
  ant as (
    select coalesce(sum(g.total), 0) as t
    from public.gastos g, m
    where g.fecha >= (m.ini - interval '1 month') and g.fecha < m.ini
  )
  select 'Has gastado ' || replace(to_char(act.t, 'FM999999990.00'), '.', ',') || ' € en ' || act.n
         || case when act.n = 1 then ' compra' else ' compras' end
         || case when ant.t > 0
                 then ' (' || case when act.t >= ant.t then '+' else '' end
                      || round((act.t - ant.t) / ant.t * 100) || ' % respecto al mes anterior)'
                 else '' end
  from act, ant;
$$;

create or replace function public.datos_informe_mensual(p_mes date, p_clave text)
returns jsonb language plpgsql security definer set search_path to 'public' as $$
declare
  ini date := date_trunc('month', p_mes)::date;
  fin date := (date_trunc('month', p_mes) + interval '1 month')::date;
  ant date := (date_trunc('month', p_mes) - interval '1 month')::date;
  prod jsonb;
begin
  if p_clave is distinct from (select valor from config_privada where clave = 'informe_clave') then
    raise exception 'no autorizado';
  end if;

  select coalesce(jsonb_agg(jsonb_build_object('nombre', nombre, 'unidades', uds, 'gastado', gastado,
                                               'precio_unidad', round(gastado / uds, 2))), '[]'::jsonb)
    into prod
  from (select upper(btrim(nombre)) nombre, sum(unidades) uds, sum(importe) gastado
        from compras_lineas where fecha >= ini and fecha < fin group by 1) p;

  return jsonb_build_object(
    'mes', to_char(ini, 'YYYY-MM'),
    'total', coalesce((select sum(total) from gastos where fecha >= ini and fecha < fin), 0),
    'compras', (select count(*) from gastos where fecha >= ini and fecha < fin),
    'total_anterior', coalesce((select sum(total) from gastos where fecha >= ant and fecha < ini), 0),
    'compra_max', coalesce((select max(total) from gastos where fecha >= ini and fecha < fin), 0),
    'gastos', coalesce((select jsonb_agg(jsonb_build_object('fecha', fecha, 'total', total) order by fecha)
                        from gastos where fecha >= ini and fecha < fin), '[]'::jsonb),
    'anadidos', (select count(*) from alimentos where fecha_registro >= ini and fecha_registro < fin),
    'por_categoria', coalesce((select jsonb_agg(jsonb_build_object('categoria', categoria, 'n', n) order by n desc)
                        from (select coalesce(categoria,'OTROS') categoria, count(*) n from alimentos
                              where fecha_registro >= ini and fecha_registro < fin group by 1) c), '[]'::jsonb),
    'caducan_pronto', coalesce((select jsonb_agg(jsonb_build_object('nombre', nombre, 'fecha', fecha_caducidad) order by fecha_caducidad)
                        from alimentos where fecha_caducidad is not null and fecha_caducidad <= current_date + 7), '[]'::jsonb),
    'en_inventario', (select count(*) from alimentos),
    'productos_n', (select count(*) from compras_lineas where fecha >= ini and fecha < fin),
    'mas_comprados', coalesce((select jsonb_agg(x) from (select x from jsonb_array_elements(prod) x
                        order by (x->>'unidades')::int desc, x->>'nombre' limit 5) t), '[]'::jsonb),
    'menos_comprados', coalesce((select jsonb_agg(x) from (select x from jsonb_array_elements(prod) x
                        order by (x->>'unidades')::int asc, x->>'nombre' limit 5) t), '[]'::jsonb),
    'mas_caros', coalesce((select jsonb_agg(x) from (select x from jsonb_array_elements(prod) x
                        order by (x->>'precio_unidad')::numeric desc, x->>'nombre' limit 5) t), '[]'::jsonb),
    'mas_baratos', coalesce((select jsonb_agg(x) from (select x from jsonb_array_elements(prod) x
                        where (x->>'precio_unidad')::numeric > 0
                        order by (x->>'precio_unidad')::numeric asc, x->>'nombre' limit 5) t), '[]'::jsonb)
  );
end $$;

-- ---------- Avisos programados (pg_cron + pg_net) ----------
-- Requiere las extensiones pg_cron y pg_net (Database > Extensions) y la función edge
-- "send-push". El secreto compartido vive en Vault (nunca en el código):
--   1. Edge Functions > Secrets: CRON_SECRET = <valor largo y aleatorio>
--   2. select vault.create_secret('<el mismo valor>', 'cron_secret');
create or replace function public.secreto_cron()
returns text language plpgsql security definer set search_path to 'public' as $$
declare v text;
begin
  select decrypted_secret into v from vault.decrypted_secrets where name = 'cron_secret';
  if v is null then
    raise exception 'falta el secreto cron_secret en Vault';
  end if;
  return v;
end $$;
revoke execute on function public.secreto_cron() from public, anon, authenticated;

-- ¿Toca avisar ahora? El cron se ejecuta cada hora; aquí se comprueba la hora y el día elegidos.
create or replace function public.toca_avisar()
returns boolean language sql stable security definer set search_path to 'public' as $$
  select exists (
    select 1 from public.ajustes a
    where a.aviso_hora = extract(hour from (now() at time zone 'Europe/Madrid'))::int
      and extract(isodow from (now() at time zone 'Europe/Madrid'))::int = any (a.aviso_dias)
  ) or not exists (select 1 from public.ajustes)
$$;
revoke execute on function public.toca_avisar() from public, anon, authenticated;

create or replace function public.notificar_caducidad()
returns void language plpgsql security definer set search_path to 'public' as $$
declare r record;
begin
  if not public.toca_avisar() then return; end if;
  for r in select id, nombre, (fecha_caducidad - current_date) as dias
           from public.alimentos
           where fecha_caducidad between current_date and current_date + 4
             and not coalesce(notificado_4d, false)
  loop
    perform net.http_post(
      url := 'https://TU-PROYECTO.supabase.co/functions/v1/send-push',
      headers := jsonb_build_object('Content-Type', 'application/json', 'x-cron-secret', public.secreto_cron()),
      body := jsonb_build_object('title', 'Caduca pronto', 'body', r.nombre || ' caduca en ' || r.dias || ' dias'));
    update public.alimentos set notificado_4d = true where id = r.id;
  end loop;
end $$;

create or replace function public.notificar_caducidad_2d()
returns void language plpgsql security definer set search_path to 'public' as $$
declare r record;
begin
  if not public.toca_avisar() then return; end if;
  for r in select id, nombre, (fecha_caducidad - current_date) as dias
           from public.alimentos
           where fecha_caducidad between current_date and current_date + 2
             and not coalesce(notificado_2d, false)
  loop
    perform net.http_post(
      url := 'https://TU-PROYECTO.supabase.co/functions/v1/send-push',
      headers := jsonb_build_object('Content-Type', 'application/json', 'x-cron-secret', public.secreto_cron()),
      body := jsonb_build_object('title', 'Caduca muy pronto', 'body', r.nombre || ' caduca en ' || r.dias || ' dias'));
    update public.alimentos set notificado_2d = true where id = r.id;
  end loop;
end $$;

create or replace function public.notificar_informe_mensual(p_forzar boolean default false)
returns void language plpgsql security definer set search_path to 'public' as $$
declare
  nombre_mes text;
begin
  if not p_forzar and extract(day from current_date + 1) <> 1 then
    return;
  end if;
  if not exists (select 1 from public.gastos where fecha >= date_trunc('month', current_date)::date) then
    return; -- sin compras este mes no hay informe
  end if;

  nombre_mes := (array['enero','febrero','marzo','abril','mayo','junio','julio','agosto','septiembre','octubre','noviembre','diciembre'])[extract(month from current_date)::int];

  perform net.http_post(
    url := 'https://TU-PROYECTO.supabase.co/functions/v1/send-push',
    headers := jsonb_build_object('Content-Type', 'application/json', 'x-cron-secret', public.secreto_cron()),
    body := jsonb_build_object('title', 'Informe de ' || nombre_mes, 'body', public.texto_informe_mensual(current_date))
  );
end $$;

-- Tareas programadas (descomenta si aún no existen):
-- Los avisos de caducidad se ejecutan cada hora y deciden según los ajustes (toca_avisar).
-- select cron.schedule('caducidad-diaria', '0 * * * *',  'select public.notificar_caducidad()');
-- select cron.schedule('caducidad-2d',     '0 * * * *',  'select public.notificar_caducidad_2d()');
-- select cron.schedule('informe-mensual',  '0 18 * * *', 'select public.notificar_informe_mensual()');

-- Si cambia la fecha de caducidad (p. ej. al volver a leerla con la cámara), los avisos
-- de caducidad vuelven a poder enviarse para la fecha nueva.
create or replace function public.reiniciar_avisos_caducidad()
returns trigger language plpgsql set search_path to 'public' as $$
begin
  if new.fecha_caducidad is distinct from old.fecha_caducidad then
    new.notificado_4d := false;
    new.notificado_2d := false;
  end if;
  return new;
end $$;

drop trigger if exists alimentos_reiniciar_avisos on public.alimentos;
create trigger alimentos_reiniciar_avisos
    before update of fecha_caducidad on public.alimentos
    for each row execute function public.reiniciar_avisos_caducidad();

-- ---------- Retiradas: lo consumido y lo tirado (estadísticas de desperdicio) ----------
create table if not exists public.retiradas (
    id          uuid primary key default gen_random_uuid(),
    user_id     uuid not null default auth.uid() references auth.users (id),
    fecha       date not null default current_date,
    nombre      text not null,
    categoria   text not null default 'OTROS',
    unidades    integer not null default 1 check (unidades > 0),
    motivo      text not null check (motivo in ('CONSUMIDO', 'TIRADO')),
    created_at  timestamptz not null default now()
);
create index if not exists retiradas_user_fecha_idx on public.retiradas (user_id, fecha);

alter table public.retiradas enable row level security;
drop policy if exists "retiradas_propias" on public.retiradas;
create policy "retiradas_propias" on public.retiradas
    for all to authenticated
    using (user_id = (select auth.uid()))
    with check (user_id = (select auth.uid()));

-- ---------- Ajustes del usuario (presupuesto mensual) ----------
create table if not exists public.ajustes (
    user_id             uuid primary key default auth.uid() references auth.users (id),
    presupuesto_mensual numeric check (presupuesto_mensual is null or presupuesto_mensual > 0),
    updated_at          timestamptz not null default now()
);

alter table public.ajustes enable row level security;
drop policy if exists "ajustes_propios" on public.ajustes;
create policy "ajustes_propios" on public.ajustes
    for all to authenticated
    using (user_id = (select auth.uid()))
    with check (user_id = (select auth.uid()));

-- ---------- Ubicaciones: nevera, congelador o despensa ----------
alter table public.alimentos
    add column if not exists ubicacion text not null default 'NEVERA'
    check (ubicacion in ('NEVERA', 'CONGELADOR', 'DESPENSA'));

-- Dónde suele guardar el usuario cada producto (clave = nombre normalizado), para sugerirlo la próxima vez.
alter table public.ajustes add column if not exists ubicaciones jsonb not null default '{}'::jsonb;
-- Productos que siempre deben haber en casa (nombres): los que faltan se sugieren en la compra
alter table public.ajustes add column if not exists basicos jsonb not null default '[]'::jsonb;
-- Cuándo avisar de lo que caduca: hora (de España) y días ISO (1 = lunes ... 7 = domingo)
alter table public.ajustes add column if not exists aviso_hora smallint not null default 8 check (aviso_hora between 0 and 23);
alter table public.ajustes add column if not exists aviso_dias smallint[] not null default '{1,2,3,4,5,6,7}';
-- Recetas escritas por el usuario (lista de {nombre, minutos, ingredientes[], pasos[]})
alter table public.ajustes add column if not exists recetas_propias jsonb not null default '[]'::jsonb;
-- Plan de comidas de la semana: {"1": "Tortilla de patatas", ...} (1 = lunes ... 7 = domingo)
alter table public.ajustes add column if not exists plan_semanal jsonb not null default '{}'::jsonb;
-- Nombres de las recetas favoritas
alter table public.ajustes add column if not exists recetas_favoritas jsonb not null default '[]'::jsonb;

-- Una sola vez, al crear la columna: lo que ya era de la categoría Congelados pasa al congelador.
--   update public.alimentos set ubicacion = 'CONGELADOR' where categoria = 'CONGELADOS' and ubicacion = 'NEVERA';

-- ---------- Integridad: al borrar un usuario se borran sus datos ----------
-- Sin esto, borrar un usuario de auth.users fallaba (o dejaba filas huérfanas) en estas tablas.
do $$
declare t text;
begin
  foreach t in array array['gastos', 'compras_lineas', 'retiradas', 'ajustes'] loop
    execute format('alter table public.%I drop constraint if exists %I', t, t || '_user_id_fkey');
    execute format(
      'alter table public.%I add constraint %I foreign key (user_id) references auth.users (id) on delete cascade',
      t, t || '_user_id_fkey');
  end loop;
end $$;

-- ---------- Permisos de las funciones (estado verificado en producción) ----------
-- Ninguna función de avisos se puede llamar desde la API: solo las ejecuta pg_cron.
revoke execute on function public.notificar_caducidad()    from public, anon, authenticated;
revoke execute on function public.notificar_caducidad_2d() from public, anon, authenticated;
revoke execute on function public.notificar_informe_mensual(boolean) from public, anon, authenticated;
revoke execute on function public.texto_informe_mensual(date) from public, anon, authenticated;
-- datos_informe_mensual(p_mes, p_clave) es pública A PROPÓSITO: la usa el flujo informe-mensual de
-- GitHub con la clave 'informe_clave' (config_privada); sin la clave lanza "no autorizado".
-- reiniciar_avisos_caducidad() es la función de un trigger (no hace nada si se llama directamente).
