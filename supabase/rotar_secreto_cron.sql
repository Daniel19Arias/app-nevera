-- =====================================================================
-- Mover el secreto del cron a Supabase Vault. NO aplicado todavía.
--
-- Orden (los avisos de caducidad no deben ejecutarse entre medias; el cron es a las 08:00 UTC):
--   1. Elige un valor largo y aleatorio (p. ej. 40+ caracteres).
--   2. Dashboard > Edge Functions > Secrets: pon CRON_SECRET = ese valor.
--   3. Aquí, en el SQL Editor, guarda el MISMO valor en Vault (una sola vez):
--        select vault.create_secret('ESE_VALOR', 'cron_secret');
--   4. Ejecuta el resto de este archivo.
--   5. Prueba: select public.notificar_caducidad_2d();  (o notificar_informe_mensual(true))
-- No subas el valor real al repositorio.
-- =====================================================================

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

-- Las tres funciones usan secreto_cron() en lugar del valor escrito en su código.
-- Vuelve a crear notificar_caducidad, notificar_caducidad_2d y notificar_informe_mensual
-- (definiciones en schema.sql) sustituyendo:
--   'x-cron-secret', 'TU_SECRETO_CRON'                          ->  'x-cron-secret', public.secreto_cron()
-- y, en notificar_informe_mensual, eliminando el bloque que extrae el secreto con
-- pg_get_functiondef y usando  secreto := public.secreto_cron();
