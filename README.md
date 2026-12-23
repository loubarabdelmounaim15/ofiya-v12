# OfiYa (Europa / España) — Marketplace de Profesionales y Oficios (v1.8.0)

Aplicación Android nativa (Kotlin + Jetpack Compose, `applicationId = com.aistudio.ofiya.kxmpzq`, versión `1.8.0` / `versionCode = 10`).

## Release (v1.8.0)
- **Secuencia de versiones:** `1.0` (`2`) → `1.1` (`3`) → `1.2.0` (`4`) → `1.3.0` (`5`) → `1.4.0` (`6`) → `1.5.0` (`7`) → `1.6.0` (`8`) → `1.7.0` (`9`) → **`1.8.0` (`10`)** (manteniendo `applicationId = com.aistudio.ofiya.kxmpzq`).
- **Actualización directa sobre v1.7.0:** `.github/workflows/build-apk.yml` conserva byte a byte la clave de firma permanente (`SHA-1: 50:8F:4A:D1:81:36:C3:20:9B:64:00:1C:84:F2:A8:60:D3:F2:7E:42`, `SHA-256: BE:71:F2:63:86:38:79:4D:F9:53:D9:A8:45:95:3E:5C:88:BF:08:30:89:07:69:9A:83:F5:7F:FA:FF:72:77:FC`), por lo que v1.8.0 actualiza encima de v1.7.0 sin desinstalar.
- **Correcciones y mejoras en v1.8.0:**
  - **Actualizador in-app endurecido (`UpdateManager` / `ApkUpdateManager`):** validación real de cabecera APK + SHA-256 opcional (`apk_sha256`), notas de versión en francés (`release_notes_fr`), mensaje diferenciado ante error de integridad y botón directo de **Reintentar** junto a descarga en navegador.
  - **300 iconos vectoriales Canvas (`CustomTradeGlyphs`):** motivos vectoriales dedicados para los 300 oficios de `TradeCatalog` integrados en `TradeIconsRegistry`.
  - **Modo oscuro integral y ES/EN/FR/CA completo:** migración completa a `MaterialTheme.colorScheme` en `LoadingSkeleton`, `AuthScreen`, `CraftsmanProfileScreen`, `ChatScreen`, `ConversationsScreen` y `CraftsmanSubscriptionScreen`, selector de idiomas responsivo y actualización de `faqA4` con mención al francés.
  - **Experiencia de mercado español y RGPD:** ordenación por relevancia según búsqueda/oficio/verificación/cercanía en `ClientHomeScreen`, desduplicación de reseñas y presupuestos PDF A4 con desglose de IVA (21%) compartibles desde `ClientRequestsScreen` y `CraftsmanDashboardScreen`, banner de verificación DNI/NIE/CIF con auto-detección en `ProV23HubScreen`, y flujo directo de eliminación de cuenta RGPD en `SupportAndSettingsScreen`.
  - **CI hermético:** pruebas JVM puras (`./gradlew :app:testDebugUnitTest`), escritura verificada de `app/google-services.json` y release `v1.8.0` (`OfiYa-v1.8.0-APK`) con `OfiYa.apk` + SHA-256.

## Funciones principales
- **Europa & Catálogo:** Directorio `EuCountries` con guía fiscal/regulatoria por país (ES, FR, PT, IT, DE, BE, NL) y 300 oficios multilingües (`TradeCatalog`).
- **Herramientas Pro:** Cronómetro interactivo con cálculo en vivo (`InteractiveWorkTimerCard`), validador oficial de DNI/NIE/CIF, IBAN ISO 13616 y VAT europeo (`OfiYaV5Features`), cuenta atrás de caducidad de oferta (48 h), confirmación de trabajo/pago con código de 4 dígitos, exportación CSV (`OfiYaCsvExporter`) y PDF A4 multilingüe (`OfiYaPdfGenerator`).
- **Mapa GPS MapLibre:** OpenFreeMap / OSM sin API key, ubicación real GPS con `FusedLocationProviderClient`, marcador azul, filtros dinámicos y estados en español.
- **Backend Supabase & Firebase:** Proyecto Supabase `knmbcwufwrbholirzlxa`, Google Sign-In vía Credential Manager y correo/contraseña, mensajería en tiempo real, Firebase Messaging (FCM) y Remote Config auto-update.
