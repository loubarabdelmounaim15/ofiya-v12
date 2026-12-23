# OfiYa (Europa / España) — Marketplace de Profesionales y Oficios (v1.9.0)

Aplicación Android nativa (Kotlin + Jetpack Compose, `applicationId = com.aistudio.ofiya.kxmpzq`, versión `1.9.0` / `versionCode = 11`).

## Release (v1.9.0)
- **Secuencia de versiones:** `1.0` (`2`) → `1.1` (`3`) → `1.2.0` (`4`) → `1.3.0` (`5`) → `1.4.0` (`6`) → `1.5.0` (`7`) → `1.6.0` (`8`) → `1.7.0` (`9`) → `1.8.0` (`10`) → **`1.9.0` (`11`)** (manteniendo `applicationId = com.aistudio.ofiya.kxmpzq`).
- **Actualización directa sobre v1.8.0:** `.github/workflows/build-apk.yml` conserva byte a byte la clave de firma permanente (`SHA-1: 50:8F:4A:D1:81:36:C3:20:9B:64:00:1C:84:F2:A8:60:D3:F2:7E:42`, `SHA-256: BE:71:F2:63:86:38:79:4D:F9:53:D9:A8:45:95:3E:5C:88:BF:08:30:89:07:69:9A:83:F5:7F:FA:FF:72:77:FC`), por lo que v1.9.0 actualiza encima de v1.8.0 sin desinstalar.
- **Novedades en v1.9.0:**
  - **Caché offline resiliente (`OfflineCacheStore`):** persistencia local de catálogo de profesionales, solicitudes y mensajes recientes tras reinicios sin red, avisos visuales de datos cacheados y botón de reintento en inicio y solicitudes.
  - **Adjuntos de fotos en chat y portfolio (`ChatAttachmentHelper` + Photo Picker):** selector oficial `PickVisualMedia` sin permisos invasivos de almacenamiento, compresión JPEG ≤ 2 MB, subida real a Supabase Storage con respaldo inline, caché Coil en disco y memoria, y visor a pantalla completa tanto en el chat como en perfiles de profesionales y edición de portfolio.
  - **Operaciones de cliente, profesional y admin:** apertura directa de disputas desde solicitudes, conteo en vivo de coincidencias y alertas en búsquedas guardadas, compartición de código de referido (`ACTION_SEND`), panel KPI agregado (`AdminAnalyticsAggregator`) y filtros de estado en colas admin.
  - **Privacidad RGPD exportable (`OfiYaPrivacyExporter`):** descarga/compartición real de tus datos personales en JSON o CSV mediante `FileProvider` desde Ajustes y Centro de Privacidad, junto con protección ante inyección de fórmulas CSV.
  - **Centralización multilingüe (ES/EN/FR/CA) y accesibilidad:** +35 nuevas claves localizadas, corrección de altura mínima escalable (`heightIn`) en tarjetas y `contentType` en listas perezosas.
  - **CI hermético:** pruebas JVM puras (`./gradlew :app:testDebugUnitTest`), escritura verificada de `app/google-services.json`, verificación `apksigner` SHA-1/SHA-256 y release `v1.9.0` (`OfiYa-v1.9.0-APK`).
- **Hoja de ruta v1.10.0:** pruebas de renderizado en teléfono físico Android (MapLibre tiles + GPS en calle, Google Credential Manager con SHA-1 CI en dispositivos reales, flujo de descarga/instalador `FileProvider` desde v1.8.0 → v1.9.0, envío/subida de fotos a buckets Supabase Storage con políticas RLS reales y recepción de notificaciones push FCM en segundo plano).

## Funciones principales
- **Europa & Catálogo:** Directorio `EuCountries` con guía fiscal/regulatoria por país (ES, FR, PT, IT, DE, BE, NL) y 300 oficios multilingües (`TradeCatalog`) con glyphs Canvas personalizados (`CustomTradeGlyphs`).
- **Herramientas Pro:** Cronómetro interactivo (`InteractiveWorkTimerCard`), validador oficial de DNI/NIE/CIF, IBAN ISO 13616 y VAT europeo (`OfiYaV5Features`), cuenta atrás de oferta (48 h), confirmación de trabajo/pago con código de 4 dígitos, exportación CSV (`OfiYaCsvExporter`) y PDF A4 con IVA 21% (`OfiYaPdfGenerator`).
- **Mapa GPS MapLibre:** OpenFreeMap / OSM sin API key, ubicación real GPS con `FusedLocationProviderClient`, marcador azul, filtros dinámicos y estados en español.
- **Backend Supabase & Firebase:** Proyecto Supabase `knmbcwufwrbholirzlxa`, Google Sign-In vía Credential Manager y correo/contraseña, mensajería en tiempo real, Firebase Messaging (FCM) y Remote Config auto-update.
