# OfiYa (Europa / España) — Marketplace de Profesionales y Oficios (v1.7.0)

Aplicación Android nativa (Kotlin + Jetpack Compose, `applicationId = com.aistudio.ofiya.kxmpzq`, versión `1.7.0` / `versionCode = 9`).

## Release (v1.7.0)
- **Secuencia de versiones:** `1.0` (`2`) → `1.1` (`3`) → `1.2.0` (`4`) → `1.3.0` (`5`) → `1.4.0` (`6`) → `1.5.0` (`7`) → `1.6.0` (`8`) → **`1.7.0` (`9`)** (manteniendo `applicationId = com.aistudio.ofiya.kxmpzq`).
- **Correcciones y mejoras en v1.7.0:**
  - **Clave de firma permanente en CI (actualizaciones sin desinstalar en v1.8.0+):** `.github/workflows/build-apk.yml` elimina el cache/generación efímera de keystore, usa `DEBUG_KEYSTORE_BASE64` (con respaldo byte-a-byte permanente embebido del `debug.keystore` del proyecto), imprime SHA-1/SHA-256 con `keytool` y `apksigner` y falla inmediatamente si el SHA-1 difiere de `50:8F:4A:D1:81:36:C3:20:9B:64:00:1C:84:F2:A8:60:D3:F2:7E:42`. (Si vienes de una build v1.6.0 firmada con la clave anterior `37:39:...`, desinstala una vez antes de instalar v1.7.0).
  - **Cadenas centralizadas (ES/EN/FR/CA) y diseño adaptable:** eliminación de cadenas sueltas en `V5FeatureCards`, `NewBookingScreen`, `LeaveReviewDialog` (`ratingStarSingular`/`ratingStarPlural`), traducción completa de las 30 categorías de `TradeCatalog` (`localizedCategory`) y selector de idiomas responsivo con `FlowRow`.
  - **Iconos de 300 oficios y modo oscuro completo:** colores de acento para las 30 categorías y ampliación de glifos en `TradeIconsRegistry`, descripciones accesibles localizadas y migración a `MaterialTheme.colorScheme` en `ClientHomeScreen`, `CraftsmanDashboardScreen`, `NewBookingScreen`, `TradesDirectoryScreen`, `NotificationsScreen`, `FavouritesScreen` y `ClientRequestsScreen`.
  - **CRUD V2.3 y auditoría Admin en Supabase:** marcar/eliminar recordatorios en `CustomerV23Hub`, eliminar entradas/plantillas y crear invitaciones de referidos en `ProV23Hub`, activar/desactivar partners y registro automático de `admin_audit_logs` en acciones de `AdminV23Queues`.
  - **CI hermético:** pruebas JVM puras (`./gradlew :app:testDebugUnitTest`), escritura verificada de `app/google-services.json` en GitHub Actions y release `v1.7.0` (`OfiYa-v1.7.0-APK`) con `OfiYa.apk` + SHA-256.

## Funciones principales
- **Europa & Catálogo:** Directorio `EuCountries` con guía fiscal/regulatoria por país (ES, FR, PT, IT, DE, BE, NL) y 300 oficios multilingües (`TradeCatalog`).
- **Herramientas Pro:** Cronómetro interactivo con cálculo en vivo (`InteractiveWorkTimerCard`), validador oficial de DNI/NIE/CIF, IBAN ISO 13616 y VAT europeo (`OfiYaV5Features`), cuenta atrás de caducidad de oferta (48 h), confirmación de trabajo/pago con código de 4 dígitos, exportación CSV (`OfiYaCsvExporter`) y PDF A4 (`OfiYaPdfGenerator`).
- **Mapa GPS MapLibre:** OpenFreeMap / OSM sin API key, ubicación real GPS con `FusedLocationProviderClient`, marcador azul, filtros dinámicos y estados en español.
- **Backend Supabase & Firebase:** Proyecto Supabase `knmbcwufwrbholirzlxa`, Google Sign-In vía Credential Manager y correo/contraseña, mensajería en tiempo real, Firebase Messaging (FCM) y Remote Config auto-update.
