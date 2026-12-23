# OfiYa (Europa / España) — Marketplace de Profesionales y Oficios (v1.3.0)

Aplicación Android nativa (Kotlin + Jetpack Compose, `applicationId = com.aistudio.ofiya.kxmpzq`, versión `1.3.0` / `versionCode = 5`).

## Release (v1.3.0)
- **Secuencia de versiones:** `1.0` (`2`) → `1.1` (`3`) → `1.2.0` (`4`) → **`1.3.0` (`5`)** (manteniendo `applicationId = com.aistudio.ofiya.kxmpzq`). El nivel funcional toma como referencia OfiYa V5.1.0 sin saltar la numeración 1.x de esta app.
- **Logo exacto:** Letra `O` naranja gruesa sobre carbón oscuro (`#212123`), tejado interior y llave inglesa crema inclinada con borde naranja (`ofiya_logo.png`, `ic_launcher_logo_fg.png`, `ic_launcher.png`, `ic_launcher_round.png`, `ic_notification_ofiya.xml`).
- **Idiomas:** Español (`es`) por defecto en primer inicio, más English (`en`), Français (`fr`) y Català (`ca`).
- **CI hermético:** Pruebas unitarias JVM puras (`./gradlew :app:testDebugUnitTest`), sin descargas de Robolectric `android-all-instrumented` en tiempo de ejecución. Release automatizado en GitHub Actions (`v1.3.0`) con `OfiYa.apk` + SHA-256.

## Funciones principales
- **Europa & Catálogo:** Directorio `EuCountries` con guía fiscal/regulatoria por país (ES, FR, PT, IT, DE, BE, NL) y catálogo multilingüe con sinónimos (`TradeCatalog`).
- **Herramientas Pro:** Cronómetro interactivo con cálculo en vivo (`InteractiveWorkTimerCard`), validador oficial de DNI/NIE/CIF y VAT europeo (`OfiYaV5Features`), cuenta atrás de caducidad de oferta (48 h), confirmación de trabajo/pago con código de 4 dígitos y exportación de informes CSV (`OfiYaCsvExporter` vía `FileProvider`).
- **Mapa GPS MapLibre:** OpenFreeMap / OSM sin API key, ubicación real GPS con `FusedLocationProviderClient`, marcador azul, filtros dinámicos y estados en español.
- **Backend Supabase & Firebase:** Proyecto Supabase `knmbcwufwrbholirzlxa` (tablas activas + constantes de referencia en `SupabaseConfig.Tables`), Google Sign-In vía Credential Manager y correo/contraseña, mensajería en tiempo real, Firebase Messaging (FCM) y auto-actualización APK vía Remote Config + `app_versions`.
