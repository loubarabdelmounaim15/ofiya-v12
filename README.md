# OfiYa (Europa / España) — Marketplace de Profesionales y Oficios (v1.15.0)

Aplicación Android nativa (Kotlin + Jetpack Compose, `applicationId = com.aistudio.ofiya.kxmpzq`, versión **`1.15.0`** / **`versionCode = 17`**).

## Release (v1.15.0)
- **Secuencia de versiones:** `1.0` (`2`) → `1.1` (`3`) → `1.2.0` (`4`) → `1.3.0` (`5`) → `1.4.0` (`6`) → `1.5.0` (`7`) → `1.6.0` (`8`) → `1.7.0` (`9`) → `1.8.0` (`10`) → `1.9.0` (`11`) → `1.10.0` (`12`) → `1.11.0` (`13`) → `1.12.0` (`14`) → `1.13.0` (`15`) → `1.14.0` (`16`) → **`1.15.0` (`17`)**.
- **Autenticación conservada intacta desde v1.14.0:** Google Web Client ID `737874273671-vpdeg9b64js2hhnik56bb2qpb0d8ilnt.apps.googleusercontent.com`, PKCE sin `state` personalizado, rechazo de `#access_token` implícito, autoconfirm.
- **Compilación Release optimizada (`assembleRelease`):**
  - `isDebuggable = false`, `isMinifyEnabled = true`, `isShrinkResources = true`.
  - Filtros ABI: `arm64-v8a` y `armeabi-v7a` únicamente (excluye `x86` / `x86_64`).
  - Dependencias sin uso comentadas en `app/build.gradle.kts` (`retrofit`, `converter-moshi`, `moshi-kotlin`, `logging-interceptor`, compiladores KSP de Room/Moshi).
- **Firma CI/CD y rotación de clave:**
  - `.github/workflows/build-apk.yml` prioriza los secretos de GitHub Actions `OFIYA_KEYSTORE_BASE64`, `OFIYA_KEYSTORE_PASSWORD`, `OFIYA_KEY_ALIAS` y `OFIYA_KEY_PASSWORD` cuando **todos** están configurados.
  - Si no existen esos secretos, cae back byte a byte al firmante permanente ya incrustado (`SHA-1: 50:8F:4A:D1:81:36:C3:20:9B:64:00:1C:84:F2:A8:60:D3:F2:7E:42`, `SHA-256: BE:71:F2:63:86:38:79:4D:F9:53:D9:A8:45:95:3E:5C:88:BF:08:30:89:07:69:9A:83:F5:7F:FA:FF:72:77:FC`) y valida `EXPECTED_SHA1`.
  - Se suben `OfiYa.apk`, `OfiYa.apk.sha256` y `app/build/outputs/mapping/release/mapping.txt` como artefactos, y se publica Release en tags `v*`.
- **Novedades en código v1.15.0:**
  - **Modo invitado y arranque rápido:** Botón *Explorar sin cuenta* en `AuthScreen` con acceso a catálogo/mapa/perfiles y redirección a acceso al intentar reservar, chatear o abrir herramientas de cuenta; splash acortado (~250 ms, 0 ms con movimiento reducido).
  - **Privacidad de ubicación y contacto:** Desplazamiento determinista público de **550–950 m** (rango 500–1000 m) mediante `OfiYaV115Features.fuzzCoordinates`; teléfono/WhatsApp y dirección exacta ocultos antes de aceptar solicitud.
  - **Asistente local de averías (sin Gemini ni API keys):** Recomendación ES/CA de oficios con avisos de seguridad para **GAS**, **ELECTRICIDAD** y **ESTRUCTURA** (112).
  - **Ranking transparente y comparador:** Explicación visible de orden no pagado (valoración, verificación, cercanía) y comparación de hasta 3 profesionales.
  - **WhatsApp oficial y Primeros 100:** Soporte y solicitud de código *Primeros 100* integrados con **`+34 604 384 136`** (`https://wa.me/34604384136`).
  - **Facturación PDF mensual (3,00 € IVA 21% incl.):** `OfiYaPdfGenerator.generateSubscriptionInvoicePdf` (base `2,48 €` + IVA `0,52 €` = `3,00 €`), numeración secuencial `OFI-YYYY-XXXXXX`, titular legal `OfiYa`, contacto `hola@ofiya.es`, sin IBAN ni códigos de cierre.
  - **Reserva y perfil:** Campo opcional de presupuesto orientativo, validación obligatoria de teléfono `+34`, aviso de cancelación gratuita (2 h tras aceptación), comparativa antes/después con slider en portafolios ≥ 2 fotos, indicador de seguridad de contraseña en registro.
  - **Seguridad de sesión y legal:** Botón *Cerrar sesión en todos los dispositivos* (`?scope=global`), tarjeta legal/RGPD (`OfiYa`, `hola@ofiya.es`, `+34 604 384 136`), aviso de MFA/TOTP para administradores, y RPC `verify_completion_code` con fallback pre-migración.

## Backend preparado (NO aplicado automáticamente)
- **Migración SQL idempotente:** `supabase/migrations/20261224_v1150.sql` — **SOLO archivo generado; NO aplicado en `knmbcwufwrbholirzlxa`**. Revísala y aplícala desde Supabase SQL Editor o CLI (`supabase db push`).
- **Edge Function FCM HTTP v1:** `supabase/functions/send-push/index.ts` — lee `FCM_SERVICE_ACCOUNT_JSON` exclusivamente desde secretos de entorno (`Deno.env.get`). Comandos manuales para desplegar fuera de este entorno:
  ```bash
  supabase secrets set FCM_SERVICE_ACCOUNT_JSON='<json-de-cuenta-de-servicio-firebase>'
  supabase functions deploy send-push
  ```

## Divulgaciones honestas (implementado vs pendiente)
- **No aplicado / no desplegado desde este entorno:** Migración SQL, Edge Function `send-push`, secretos GitHub Actions (`OFIYA_KEYSTORE_*`), push/tag `v1.15.0`, publicación en Release y registro de versión en `app_versions`.
- **Diferido / sin dinero real:** Pasarela bancaria/cobros reales siguen desactivados; el campo IBAN permanece vacío por defecto. No existe MFA en el flujo nativo de la app (solo aviso informativo para cuentas `admin`).
- **Pendiente de verificación en teléfono físico (Huawei POT-LX1):** Arranque rápido en español, Google Sign-In / PKCE `ofiya://auth`, tamaño real y fluidez de `app-release.apk` con R8 + ARM ABI, enlaces WhatsApp `+34 604 384 136`, PDF de factura, GPS/ubicación aproximada, y recepción push FCM tras desplegar `send-push`.
