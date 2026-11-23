# Backup semanal cifrado

El flujo `Backup semanal` (GitHub Actions) hace cada domingo un `pg_dump` del esquema `public`
(todos los datos de la app), lo cifra con AES-256 y lo guarda 90 días como artefacto del repositorio.
Sin la contraseña, el archivo no se puede abrir: **guárdala en tu gestor de contraseñas**.

## Preparación (una vez)
1. Supabase > Project Settings > Database > Connection string > **Session pooler** (funciona por IPv4).
   Sustituye `[YOUR-PASSWORD]` por la contraseña de la base de datos.
2. GitHub > Settings > Secrets and variables > Actions:
   - `SUPABASE_DB_URL` = esa cadena de conexión.
   - `BACKUP_PASSPHRASE` = una contraseña larga y aleatoria (la que usarás para restaurar).
3. Actions > Backup semanal > Run workflow, para comprobar que funciona.

## Restaurar
```bash
gpg --output frescor.dump --decrypt frescor-AAAA-MM-DD.dump.gpg     # pide la contraseña
pg_restore --no-owner --clean --if-exists --schema=public -d "<cadena de conexión>" frescor.dump
```
Para ver el contenido sin tocar nada: `pg_restore -l frescor.dump`.
Para probar la restauración sin riesgo, hazla contra un proyecto de Supabase vacío o una base local.
