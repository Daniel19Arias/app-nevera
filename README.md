# Frescor (App Nevera)

Inventario de nevera con Kotlin Multiplatform + Compose Multiplatform.
Escáner de códigos de barras, OCR de tickets y fechas de caducidad, Open Food Facts y Supabase.

## Configuración
1. Copia `secrets.properties.example` a `secrets.properties` y rellena URL y clave de Supabase.
2. Ejecuta `supabase/schema.sql` en el SQL Editor de Supabase (`seed_demo.sql` es opcional).
3. Añade tu `app/google-services.json` (Firebase).
4. Android: `./gradlew :app:assembleDebug`. iOS: ver `iosApp/README.md`.
