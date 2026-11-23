# Distribuir el APK a todos los móviles

El workflow `.github/workflows/apk.yml` compila un APK firmado desde `main` y lo publica como Release
(`Frescor.apk`). **Se lanza a mano**, no al fusionar: GitHub → Actions → APK → Run workflow (rama `main`).
Sin los secretos se salta sin fallar.

## 1. Crear la clave de firma (una sola vez)

```bash
keytool -genkeypair -v -keystore frescor.jks -alias frescor -keyalg RSA -keysize 2048 -validity 10000
base64 -w0 frescor.jks > frescor.jks.b64   # macOS: base64 -i frescor.jks -o frescor.jks.b64
```

Guarda `frescor.jks` y su contraseña fuera del repo (si la pierdes, nadie podrá actualizar la app
sin desinstalarla). Nunca la subas a git.

## 2. Secretos del repo (Settings → Secrets and variables → Actions)

| Secreto | Valor |
|---|---|
| `ANDROID_KEYSTORE_BASE64` | contenido de `frescor.jks.b64` |
| `ANDROID_KEYSTORE_PASSWORD` | contraseña del keystore |
| `ANDROID_KEY_ALIAS` | `frescor` |
| `ANDROID_KEY_PASSWORD` | contraseña de la clave |
| `GOOGLE_SERVICES_JSON_BASE64` | `base64 -w0 app/google-services.json` |
| `SUPABASE_URL` / `SUPABASE_KEY` | los de tu `secrets.properties` (`supabase.url` / `supabase.key`) |

## 3. Instalar en cada móvil

Abre el repo en el navegador del móvil (con sesión de GitHub) → Releases → último → `Frescor.apk`
→ instalar (permitir "instalar apps desconocidas" la primera vez). Las siguientes versiones se
instalan encima y conservan los datos.

Nota: la primera vez hay que desinstalar la versión que instalaste desde Android Studio, porque
está firmada con otra clave. Tus datos están en Supabase, no se pierden.

## 4. Avisar a los testers con Firebase App Distribution (opcional)

Sirve para dar la app a otras personas sin acceso al repo: cada versión nueva les llega por correo.

1. Firebase Console → tu proyecto → **App Distribution** → Empezar → pestaña **Testers y grupos**
   → crea el grupo `testers` y añade sus correos.
2. Google Cloud Console (mismo proyecto) → IAM y administración → **Cuentas de servicio** → Crear:
   nombre `ci-distribucion`, rol **Firebase App Distribution Admin**.
   Dentro de la cuenta → Claves → Agregar clave → JSON (se descarga un archivo).
3. Secreto del repo `FIREBASE_SERVICE_ACCOUNT_JSON` = el **contenido completo** de ese JSON (texto, no base64).
   Bórralo de tu ordenador después de guardarlo.

Sin ese secreto el paso se salta; con él, cada vez que se lanza el workflow sube el APK a Firebase además de a la Release.
