# OfiYa (España) — Marketplace de Profesionales y Oficios (V1.2.0)

Aplicación Android nativa (Kotlin + Jetpack Compose, `applicationId = com.aistudio.ofiya.kxmpzq`, versión `1.2.0` / `versionCode = 4`).

## Release Plan (V1.2.0)
- **V1.0** was initial release: `versionName = 1.0`, `versionCode = 2`.
- **V1.1** added Messenger & Auto-Update: `versionName = 1.1`, `versionCode = 3`.
- **V1.2.0** is the current production version: `versionName = 1.2.0`, `versionCode = 4`, integrating MapLibre Android SDK with OpenFreeMap vector tiles, FusedLocationProviderClient GPS distance calculation and location puck, animated exact-logo splash, and Spanish first-launch localization.
- Signed with the stable debug keystore (`debug.keystore`), published at a direct HTTPS APK URL, with Remote Config and Supabase `app_versions` fallback.

## Arquitectura y Configuración

### 1. Supabase (Base de datos, Auth, Messenger Realtime)
- **Project URL:** `https://knmbcwufwrbholirzlxa.supabase.co`
- **Publishable / Anon Key:** configured as a secure fallback in `SupabaseConfig.kt` (protected with RLS).
- **Tablas PostgreSQL + RLS:** `profiles`, `craftsmen`, `service_requests`, `messages`, `reviews`, `notifications`, `subscriptions`, `support_tickets`, `favourites`, `app_versions`.

### 2. Google Sign-In & Email Auth
- Working Google Sign-In via Supabase Auth + Jetpack Credential Manager requesting ID token with Web Client ID (`737874273671-vpdeg9b64js2hhnik56bb2qpb0d8ilnt.apps.googleusercontent.com`).
- Email/password login and signup with Spanish error messages, email format validation, and duplicate signup handling.

### 3. MapLibre GPS Map (OpenFreeMap / OSM)
- Integrated MapLibre Android SDK (`org.maplibre.gl:android-sdk:11.5.0`) with Free OpenFreeMap liberty tiles (no API key required).
- Real GPS location tracking via FusedLocationProviderClient, distance calculation and sorting of Spanish craftsmen, permission rationale in Spanish, re-centre button, and interactive pin selection.

### 4. Auto-Update & Push Notifications (FCM)
- Real auto-update check on launch and manual check in Ajustes via Firebase Remote Config and Supabase `app_versions`.
- FCM push notifications with notification channels (`ofiya_channel_requests`, `ofiya_channel_messages`, `ofiya_channel_subscriptions`), push token saved to profile, and deep links to chat/requests.
