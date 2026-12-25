# OfiYa (Europa / España) — Marketplace de Profesionales y Oficios (v1.18.0)

Aplicación Android nativa (Kotlin + Jetpack Compose, `applicationId = com.aistudio.ofiya.kxmpzq`, versión **`1.18.0`** / **`versionCode = 20`**).

## Release (v1.18.0) — Mejora exclusivamente visual
- **Secuencia de versiones:** `1.0` (`2`) → ... → `1.16.0` (`18`) → `1.17.0` (`19`) → **`1.18.0` (`20`)**.
- **Design-only (10 frentes visuales):** Tipografías locales `Outfit` + `Plus Jakarta Sans`, paleta warm charcoal/amber/cream refinada con contraste WCAG AAA (`Charcoal950` sobre `AmberPrimary` en modo claro y oscuro), cold-start charcoal sin destello blanco, splash animado respetando movimiento reducido, `AnimatedCraftIcon`/`OnboardingScreen` sin `rememberInfiniteTransition` cuando `LocalReducedMotion` está activo, `OfiYaVisualSystem.kt` con 7 ilustraciones Canvas propias + `OfiYaKpiTile` + `OfiYaStatusDotPill`, cortina real antes/después en `CraftsmanProfileScreen`, stepper conectado en `ClientRequestsScreen` y corrección de contraste oscuro en `PostSignInRoleChoiceDialog`.
- **Sin cambios en lógica:** Auth (`...d8ilnt`), PKCE, autoconfirm, invitado, selector de idioma, cambio de rol, notificaciones v1.16, semillas españolas v1.17, IBAN vacío, WhatsApp `+34 604 384 136`, firma permanente y CI R8/ARM permanecen intactos.
- **Autenticación conservada intacta desde v1.14.0/v1.15.0:** Google Web Client ID `737874273671-vpdeg9b64js2hhnik56bb2qpb0d8ilnt.apps.googleusercontent.com`, PKCE sin `state` personalizado, rechazo de `#access_token` implícito, autoconfirm y modo invitado.
- **Compilación Release optimizada (`assembleRelease`):**
  - `isDebuggable = false`, `isMinifyEnabled = true`, `isShrinkResources = true`.
  - Filtros ABI: `arm64-v8a` y `armeabi-v7a` únicamente (excluye `x86` / `x86_64`).
- **Firma CI/CD y rotación de clave:**
  - `.github/workflows/build-apk.yml` prioriza los secretos de GitHub Actions `OFIYA_KEYSTORE_BASE64`, `OFIYA_KEYSTORE_PASSWORD`, `OFIYA_KEY_ALIAS` y `OFIYA_KEY_PASSWORD` cuando **todos** están configurados.
  - Si no existen esos secretos, cae back byte a byte al firmante permanente ya incrustado (`SHA-1: 50:8F:4A:D1:81:36:C3:20:9B:64:00:1C:84:F2:A8:60:D3:F2:7E:42`, `SHA-256: BE:71:F2:63:86:38:79:4D:F9:53:D9:A8:45:95:3E:5C:88:BF:08:30:89:07:69:9A:83:F5:7F:FA:FF:72:77:FC`) y valida `EXPECTED_SHA1`.
  - Se suben `OfiYa.apk`, `OfiYa.apk.sha256` y `app/build/outputs/mapping/release/mapping.txt` como artefactos, y se publica Release en tags `v*`.
- **Novedades en código v1.16.0:**
  - **Panel Admin "Páginas de descarga" + QR local:** Nueva pestaña en `AdminPanelScreen` para configurar `landing_base_url` en `app_config`, filtrar etiquetas opcionales *Ciudad* / *Oficio* (slugificadas y omitidas si vacías), y generar 8 enlaces (`ES`/`CA`/`EN`/`FR` × `cliente`/`profesional`) con copiar, WhatsApp, hoja de compartir Android, vista previa y **código QR ISO-18004 generado localmente en Kotlin (`QrCodeEncoder` / `QrCodeImage`)** sin librerías ni servicios externos.
  - **Selector de idioma inicial (`LanguagePickerScreen`):** En el primer arranque sin idioma guardado (`hasSavedLanguage() == false`), muestra selector con banderas nativas en Canvas (`Español` preseleccionado), vista previa en directo y cambio de idioma desde cabecera para invitados.
  - **Splash animado + salto inmediato + Movimiento reducido:** `SplashScreen` (~1150 ms) con anillo naranja animado, botón *Saltar* arriba a la derecha y toque en cualquier zona; nuevo interruptor *Reducir animaciones* en Ajustes (`LocalReducedMotion`), transiciones direccionales entre pantallas, *Pull-to-Refresh* en Inicio/Solicitudes, stepper de progreso de reserva y checkmark animado al enviar.
  - **Sistema tipado de notificaciones y corrección `device_tokens` (v1.16.0):**
    - Corrección crítica P0 en `saveFcmTokenToProfile`: upsert sobre conflicto único `fcm_token` (`device_tokens_fcm_token_key`), eliminación del campo erróneo `"token"`, metadatos de dispositivo (`device_model`, `device_manufacturer`, `app_version`, `locale`, `is_active`), verificación post-escritura, aplazamiento seguro para invitados (`guest_pending`) y saneamiento de tokens en `ErrorReporter`.
    - **21 tipos tipados** organizados en **6 canales Android** (`messages`, `requests`, `subscriptions`, `support`, `alerts`, `marketing`) con `VISIBILITY_PRIVATE`, opt-outs por categoría en Ajustes/Notificaciones, tope semanal de marketing (`<= 2 / 7 días`), horario silencioso `22:00–08:00` con exención urgente, respaldo de sondeo cada 15 min via `NotificationPollJobService` (`JobScheduler`) para Huawei/sin GMS y botón **Enviar notificación de prueba** (local + Edge Function `send-fcm-push`).
    - **Panel Admin ampliado:** Búsqueda/filtro por rol y modal de detalle en Usuarios (rol solo lectura por seguridad), pestaña Reservas con filtro y detalle, cola en vivo de Suscripciones/Pagos (`approve`/`reject` + aviso RLS), Configuración (`app_versions` + prueba push) y **Compositor de Marketing multilingüe (ES/CA/EN/FR)** con ciudad/oficio, programación, deep link, vista previa y envío/cola via `push_campaigns` + `send-fcm-push`.
  - **Auditoría y corrección de fallos:**
    - Decodificación de fotos movida fuera del hilo principal (`Dispatchers.IO`) en reservas, chat, portafolio pro y soporte.
    - Buckets de Storage unificados (`booking-photos`, `chat-photos`, `portfolio`) y devolución de URL firmada (`storageCreateSignedUrl`, 24 h) en buckets privados (`job-photos`, `chat-photos`, `booking-photos`, `verification-docs`, `diary-photos`).
    - Privacidad de teléfono entre pares corregida (`resolveSafePeerPhone`): el cliente ve el teléfono del profesional (o viceversa) solo tras aceptar la solicitud y nunca su propio teléfono.
    - Factura PDF de suscripción (`OfiYaPdfGenerator.generateSubscriptionInvoicePdf`) y selector inicial de idioma localizados íntegramente en ES/CA/EN/FR.

## Backend preparado (NO aplicado automáticamente)
- **Migración SQL idempotente `app_config`:** `supabase/migrations/20261224_v1160_app_config.sql` — **SOLO archivo generado; NO aplicado en `knmbcwufwrbholirzlxa`**. Crea `public.app_config`, políticas RLS (`SELECT` público limitado a `landing_base_url`, escritura solo `is_admin()`) y semilla segura `https://CONFIGURE_LANDING_URL.invalid`.
- **Migración SQL idempotente de Notificaciones y Admin:** `supabase/migrations/20261224_v1160_notifications_admin.sql` — **SOLO archivo generado; NO aplicado automáticamente**. Añade columnas `language` / `notifications_opt_out` / `notification_prefs` a `profiles`, esquema + índice único `device_tokens_fcm_token_key` + RLS propietario en `device_tokens`, metadatos en `notifications`, columnas multilingües/segmentación en `push_campaigns` y `admin_audit_logs`.
- **Edge Function canónica única:** `supabase/functions/send-fcm-push/index.ts` (usa exclusivamente secreto `FCM_SERVICE_ACCOUNT_JSON`, soporta 21+ tipos, 6 canales, ES/CA/EN/FR, visibilidad privada en bloqueo, puerta exclusiva para `first_100_seats_remaining` y desactivación de tokens obsoletos). La antigua copia duplicada `send-push/index.ts` fue eliminada.
- **Migración previa v1.15.0:** `supabase/migrations/20261224_v1150.sql`.

## Divulgaciones honestas (implementado vs pendiente)
- **No aplicado / no desplegado desde este entorno:** Migraciones SQL (`20261224_v1160_app_config.sql`, `20261224_v1160_notifications_admin.sql`, `20261224_v1150.sql`), despliegue de Edge Function `send-fcm-push`, configuración del secreto `FCM_SERVICE_ACCOUNT_JSON` en Supabase, dominio real para `landing_base_url`, secretos GitHub Actions (`OFIYA_KEYSTORE_*`), push/tag `v1.16.0`.
- **Diferido / sin dinero real:** Pasarela bancaria/cobros reales siguen desactivados; IBAN vacío.
- **Pendiente de verificación en teléfono físico (Huawei POT-LX1):** Registro real del token FCM y upsert contra `device_tokens` tras aplicar la migración, entrega push real tras desplegar `send-fcm-push`, respaldo `NotificationPollJobService` en Huawei sin GMS, compositor/suscripciones admin en sesión real, primer arranque con `LanguagePickerScreen` y carga de imágenes privadas con URL firmada.

