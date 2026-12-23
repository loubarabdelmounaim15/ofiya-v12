# OfiYa (España) — Marketplace de Profesionales y Oficios (V1.2.0)

Aplicación Android nativa (Kotlin + Jetpack Compose, `applicationId = com.aistudio.ofiya.kxmpzq`, versión `1.2.0` / `versionCode = 4`).

## Release Plan (V1.2.0)
- **V1.0** was initial release: `versionName = 1.0`, `versionCode = 2`.
- **V1.1** added Messenger & Auto-Update: `versionName = 1.1`, `versionCode = 3`.
- **V1.2.0** is the current production version: `versionName = 1.2.0`, `versionCode = 4`, integrating MapLibre Android SDK with OpenFreeMap vector tiles, FusedLocationProviderClient GPS distance calculation and blue location puck, animated exact-logo splash (~1.8s with Harfi geometric lattice), warm shimmer loading skeletons, reduced-motion support, marketplace sorting chips, and Spanish first-launch localization.
- Signed with a stable debug keystore (`debug.keystore`), published via GitHub Releases (`v1.2.0`) as a direct HTTPS APK (`OfiYa.apk`), with Remote Config and Supabase `app_versions` fallback.

## Arquitectura y Configuración

### 1. Identidad Visual y Logo Exacto
- Reutilización centralizada del componente `OfiYaBrandLogo` (`ofiya_logo.png` / `ic_launcher_logo_fg.png` / `ic_notification_ofiya.xml`: letra `O` dorada con casa/tejado y tipografía `OfiYa` sobre `#191814`) con `ContentScale.Fit` y relleno seguro para evitar recortes o deformaciones en splash, onboarding, autenticación, cabeceras, perfil, estados vacíos y diálogo de actualización.
- Paleta cálida Harfi (carbón / ámbar / crema), iconos de oficio animados, esqueletos de carga y respeto de `LocalReducedMotion`.

### 2. Supabase (Base de datos, Auth, Messenger Realtime)
- **Project URL:** `https://knmbcwufwrbholirzlxa.supabase.co`
- **Publishable / Anon Key:** configured as a secure fallback in `SupabaseConfig.kt` (protected with RLS).
- **Tablas PostgreSQL + RLS:** `profiles`, `craftsmen`, `service_requests`, `messages`, `reviews`, `notifications`, `subscriptions`, `support_tickets`, `favourites`, `app_versions`.

### 3. Google Sign-In & Email Auth
- Working Google Sign-In via Supabase Auth + Jetpack Credential Manager requesting ID token with Web Client ID (`737874273671-vpdeg9b64js2hhnik56bb2qpb0d8ilnt.apps.googleusercontent.com`).
- Email/password login and signup with Spanish error messages, email format validation (`Patterns.EMAIL_ADDRESS`), input trimming, and duplicate signup handling.

### 4. Marketplace y MapLibre GPS Map (OpenFreeMap / OSM)
- Chips de ordenación en el marketplace: **Recomendados**, **Mejor valorados**, **Menor precio** y **Más cercanos** (distancia calculada por GPS/ciudad).
- Integrated MapLibre Android SDK (`org.maplibre.gl:android-sdk:11.5.0`) with Free OpenFreeMap liberty tiles (no API key required).
- Real GPS location tracking via FusedLocationProviderClient (`getCurrentLocation` fallback), MapLibre blue GPS puck, dynamic markers synced to active filters, animated city camera transitions, permission-denied and offline/error Spanish states, and interactive pin selection.

### 5. Auto-Update, Push Notifications (FCM) y CI APK Build
- Real auto-update check on launch and manual check in Ajustes via Firebase Remote Config and Supabase `app_versions`, validating HTTP/HTTPS URL schemes on browser fallback.
- FCM push notifications with notification channels (`ofiya_channel_requests`, `ofiya_channel_messages`, `ofiya_channel_subscriptions`), push token saved to profile, and deep links to chat/requests.
- GitHub Actions workflow (`.github/workflows/build-apk.yml`) runs unit/Robolectric tests (`./gradlew :app:testDebugUnitTest`), uses `DEBUG_KEYSTORE_BASE64` if provided or generates/caches a stable `debug.keystore` via `keytool` (no secrets required), uploads `OfiYa.apk` + SHA-256 checksum, and publishes/updates GitHub Release `v1.2.0`.
