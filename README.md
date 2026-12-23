# OfiYa (Europa / España) — Marketplace de Profesionales y Oficios (v1.6.0)

Aplicación Android nativa (Kotlin + Jetpack Compose, `applicationId = com.aistudio.ofiya.kxmpzq`, versión `1.6.0` / `versionCode = 8`).

## Release (v1.6.0)
- **Secuencia de versiones:** `1.0` (`2`) → `1.1` (`3`) → `1.2.0` (`4`) → `1.3.0` (`5`) → `1.4.0` (`6`) → `1.5.0` (`7`) → **`1.6.0` (`8`)** (manteniendo `applicationId = com.aistudio.ofiya.kxmpzq`).
- **Correcciones principales en v1.6.0:**
  - **Validación y PDF:** validación oficial de IBAN ISO 13616 Mod-97 (`OfiYaV5Features.validateIban`), validación de código postal español (`01000..52999`) al editar perfil, protección contra `NaN`/`Infinity` en cronómetro/tarifas/PDF y cierre seguro `try/finally` en `OfiYaPdfGenerator`.
  - **Auth, Sesión y Supabase:** refresco forzado de JWT en respuestas HTTP `401`, limpieza de literales `"null"` y números no finitos en `AuthManager`, `SupabaseClient`, `SupabaseRealtimeClient`, `SupabaseV23Client` y `OfiYaRepository`, además de fallbacks `is_read`/`read` al marcar mensajes como leídos.
  - **Navegación y Ciclo de vida:** pila real `routeBackStack` con `navigateBack()` (reactiva sondeo de chat al volver), guardia de rol `admin` en `AdminV23Queues`, estados de entidad no encontrada con Reintentar/Volver, y corrección de `downloadState` obsoleto al regresar de ajustes de instalación de APK desconocidos.
  - **FCM y Auto-actualización:** reintento de sincronización de token FCM si falla el guardado en Supabase, fallback `job_request_id` en notificaciones, limpieza de archivo temporal en descargas fallidas y desempate de `UpdateManager` por `isMandatory` y notas de versión.
  - **Mapa MapLibre y UX / Modo Oscuro:** chips de ciudad interactivos con toggle para volver a toda España, distancias formateadas según el idioma activo, cancelación de cargas solapadas, `FlowRow` y botones de reintento en los hubs V2.3, estados vacíos en Admin, alineación a `MaterialTheme.colorScheme`, limpieza del IBAN de ejemplo en francés y cadenas ES/EN/FR/CA actualizadas.
  - **CI hermético:** pruebas JVM puras (`./gradlew :app:testDebugUnitTest`), escritura verificada de `app/google-services.json` en GitHub Actions y release `v1.6.0` con `OfiYa.apk` + SHA-256.

## Funciones principales
- **Europa & Catálogo:** Directorio `EuCountries` con guía fiscal/regulatoria por país (ES, FR, PT, IT, DE, BE, NL) y 300 oficios multilingües (`TradeCatalog`).
- **Herramientas Pro:** Cronómetro interactivo con cálculo en vivo (`InteractiveWorkTimerCard`), validador oficial de DNI/NIE/CIF, IBAN ISO 13616 y VAT europeo (`OfiYaV5Features`), cuenta atrás de caducidad de oferta (48 h), confirmación de trabajo/pago con código de 4 dígitos, exportación CSV (`OfiYaCsvExporter`) y PDF A4 (`OfiYaPdfGenerator`).
- **Mapa GPS MapLibre:** OpenFreeMap / OSM sin API key, ubicación real GPS con `FusedLocationProviderClient`, marcador azul, filtros dinámicos y estados en español.
- **Backend Supabase & Firebase:** Proyecto Supabase `knmbcwufwrbholirzlxa`, Google Sign-In vía Credential Manager y correo/contraseña, mensajería en tiempo real, Firebase Messaging (FCM) y Remote Config auto-update.
