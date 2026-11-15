# iOS (requiere un Mac con Xcode)

El código compartido y la cámara iOS (AVFoundation + Vision) ya están en `shared/src/iosMain`.
Escrito sin poder compilarlo: al primer build pueden salir ajustes menores de firmas.

## Pasos en el Mac
1. Instala Xcode (App Store) y JDK 17+. Abre una terminal en la raíz del proyecto.
2. Xcode → File → New → Project → iOS App (SwiftUI), nombre `iosApp`, guárdalo en esta carpeta `iosApp/`.
   Borra el `ContentView.swift`/`iosAppApp.swift` que genere y añade los de `iosApp/iosApp/`.
3. Target → Build Phases → "+" → New Run Script Phase, ANTES de "Compile Sources":
   ```
   cd "$SRCROOT/.."
   ./gradlew :shared:embedAndSignAppleFrameworkForXcode
   ```
4. Target → Build Settings:
   - "User Script Sandboxing" = No
   - "Framework Search Paths" += `$(SRCROOT)/../shared/build/xcode-frameworks/$(CONFIGURATION)/$(SDK_NAME)`
   - "Other Linker Flags" += `-framework Shared`
5. Target → Info (Info.plist), añade:
   - `NSCameraUsageDescription` = "Para escanear códigos de barras, tickets y fechas"
   - `SUPABASE_URL` y `SUPABASE_KEY` = los de `secrets.properties`
6. Conecta el iPhone (Modo desarrollador activado), elige tu Apple ID en Signing & Capabilities y pulsa Run.
