# Instalar Frescor en un iPhone con Sideloadly (gratis)

La app se compila en GitHub Actions (flujo **iOS (.ipa sin firmar)**) y se firma en tu ordenador con
Sideloadly y tu Apple ID gratuito. No hace falta un Mac propio ni pagar el programa de desarrollador.

## 1. Obtener el .ipa
1. GitHub > Actions > **iOS (.ipa sin firmar)** > **Run workflow**.
2. Cuando acabe (unos 15–30 min), abre la ejecución y descarga el artefacto **Frescor-ipa-sin-firmar**
   (es un .zip con `Frescor.ipa` dentro). Se conserva 14 días.

## 2. Firmar e instalar
1. Instala **Sideloadly** (sideloadly.io) en Windows o Mac, e **iTunes y iCloud descargados desde
   apple.com** (no los de la Microsoft Store) si usas Windows.
2. Conecta el iPhone por USB y acepta "Confiar en este ordenador".
3. Arrastra `Frescor.ipa` a Sideloadly, escribe tu Apple ID y pulsa **Start**.
4. En el iPhone: Ajustes > General > VPN y gestión de dispositivos > tu Apple ID > **Confiar**.
5. Ajustes > Privacidad y seguridad > **Modo desarrollador** (iOS 16+): actívalo y reinicia.

## Límites de la firma gratuita (son de Apple, no de la app)
- La firma **caduca a los 7 días**: hay que volver a firmar con Sideloadly (o activar su renovación automática
  con el ordenador encendido y en la misma red).
- Máximo 3 apps firmadas a la vez y 10 identificadores de app nuevos por semana por Apple ID.
- **Sin notificaciones push** (Apple las exige con cuenta de pago): el aviso de caducidad no llegará al iPhone.
  El resto (nevera, lista, recetas, gastos…) funciona igual.
- El código de iOS **nunca se ha probado en un iPhone**; puede haber fallos que en Android no hay.
