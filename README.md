# OfiYa (Europa / España) — Marketplace de Profesionales y Oficios (v1.4.0)

Aplicación Android nativa (Kotlin + Jetpack Compose, `applicationId = com.aistudio.ofiya.kxmpzq`, versión `1.4.0` / `versionCode = 6`).

## Release (v1.4.0)
- **Secuencia de versiones:** `1.0` (`2`) → `1.1` (`3`) → `1.2.0` (`4`) → `1.3.0` (`5`) → **`1.4.0` (`6`)** (manteniendo `applicationId = com.aistudio.ofiya.kxmpzq`). El nivel funcional toma como referencia OfiYa V5.1.0 sin saltar la numeración 1.x de esta app.
- **Catálogo de 300 oficios animados:** `TradeCatalogSeed` (1–100) + `TradeCatalogExtendedA` (101–200) + `TradeCatalogExtendedB` (201–300) unidos en `TradeCatalog` con nombres multilingües ES/EN/FR/CA, sinónimos de búsqueda, `TradeIconsRegistry` (`AnimatedTradeBadgeIcon` respetando movimiento reducido) y pantalla `TradesDirectoryScreen`.
- **Centros V2.3 conectados a Supabase real (`knmbcwufwrbholirzlxa`):**
  - `CustomerV23HubScreen`: búsquedas guardadas, recordatorios de mantenimiento, casos de éxito y solicitudes de privacidad RGPD.
  - `ProV23HubScreen`: diario de obra, plantillas de presupuesto, referidos/códigos promo, campañas de temporada, envío de verificación DNI/NIE/CIF y exportación de presupuestos PDF (`OfiYaPdfGenerator` vía `FileProvider`).
  - `AdminV23QueuesScreen`: cola de verificaciones, disputas, solicitudes RGPD, campañas push, socios y registro de auditoría.
- **Auto-actualización reforzada:** `UpdateManager` soporta claves `ofiya_*` y alias de referencia (`latest_version_code`, `latest_version_name`, `apk_url`, `force_update`, `release_notes`), fusiona Remote Config + `app_versions` + `app_updates`, verifica cabecera APK/ZIP (`PK\x03\x04`) y `Content-Length`, guía de permisos de fuentes desconocidas y aviso de conflicto de firma.
- **Logo exacto:** Letra `O` naranja gruesa sobre carbón oscuro (`#212123`), tejado interior y llave inglesa crema inclinada con borde naranja (`ofiya_logo.png`, `ic_launcher_logo_fg.png`, `ic_launcher.png`, `ic_launcher_round.png`, `ic_notification_ofiya.xml`).
- **Idiomas:** Español (`es`) por defecto en primer inicio, más English (`en`), Français (`fr`) y Català (`ca`).
- **CI hermético:** Pruebas unitarias JVM puras (`./gradlew :app:testDebugUnitTest`), escritura verificada de `app/google-services.json` en GitHub Actions y release automatizado `v1.4.0` con `OfiYa.apk` + SHA-256.

## Funciones principales
- **Europa & Catálogo:** Directorio `EuCountries` con guía fiscal/regulatoria por país (ES, FR, PT, IT, DE, BE, NL) y 300 oficios multilingües (`TradeCatalog`).
- **Herramientas Pro:** Cronómetro interactivo con cálculo en vivo (`InteractiveWorkTimerCard`), validador oficial de DNI/NIE/CIF y VAT europeo (`OfiYaV5Features`), cuenta atrás de caducidad de oferta (48 h), confirmación de trabajo/pago con código de 4 dígitos, exportación CSV (`OfiYaCsvExporter`) y PDF A4 (`OfiYaPdfGenerator`).
- **Mapa GPS MapLibre:** OpenFreeMap / OSM sin API key, ubicación real GPS con `FusedLocationProviderClient`, marcador azul, filtros dinámicos y estados en español.
- **Backend Supabase & Firebase:** Proyecto Supabase `knmbcwufwrbholirzlxa`, Google Sign-In vía Credential Manager y correo/contraseña, mensajería en tiempo real, Firebase Messaging (FCM) y Remote Config auto-update.
