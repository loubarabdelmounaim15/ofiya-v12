# OfiYa (Europa / España) — Marketplace de Profesionales y Oficios (v1.5.0)

Aplicación Android nativa (Kotlin + Jetpack Compose, `applicationId = com.aistudio.ofiya.kxmpzq`, versión `1.5.0` / `versionCode = 7`).

## Release (v1.5.0)
- **Secuencia de versiones:** `1.0` (`2`) → `1.1` (`3`) → `1.2.0` (`4`) → `1.3.0` (`5`) → `1.4.0` (`6`) → **`1.5.0` (`7`)** (manteniendo `applicationId = com.aistudio.ofiya.kxmpzq`).
- **Correcciones principales en v1.5.0:**
  - **Navegación & 300 oficios:** tocar cualquier oficio en `TradesDirectoryScreen` filtra `ClientHomeScreen` con `pendingTradeSearch` (se limpia al cerrar sesión).
  - **Modo oscuro & textos centralizados:** `OfiYaTheme` respeta `isSystemInDarkTheme()` con `OfiYaDarkColorScheme`, `TradesDirectoryScreen` usa `MaterialTheme.colorScheme.surface`, `ChatScreen` formatea horas según el idioma activo, y se centralizaron en ES/EN/FR/CA las etiquetas de herramientas V2.3, privacidad RGPD, audiencias push, estados y botones de administración.
  - **Auth / Google Sign-In:** validación de formato de correo en `AuthManager.signInWithEmail`/`signUpWithEmail` (`AuthErrorKey.INVALID_EMAIL`) y `clearCredentialState` en `signOut()` para cambiar de cuenta Google sin errores.
  - **Mapa GPS MapLibre:** permisos `ACCESS_FINE_LOCATION` + `ACCESS_COARSE_LOCATION`, respaldo nativo `LocationManager` si `FusedLocationProviderClient` falla, mapeo exacto por `marker.id` (evita colisiones en ciudades con varios profesionales) y guardia `isDestroyed` contra doble `onDestroy()`.
  - **Red, Realtime y Mensajería:** reintentos con backoff exponencial para peticiones `GET` transitorias (`429`/`502`/`503`/`504`/`IOException`), backoff exponencial en `SupabaseRealtimeClient` (2 s → 30 s) y fallbacks de esquema (`request_id`/`job_request_id`, `text`/`body`, `read`/`is_read`, `body`/`message`).
  - **Notificaciones FCM:** sincronización real del token en `device_tokens` además de `profiles.fcm_token`, deduplicación en ventana de 10 s, IDs deterministas y manejo limpio de `403`/`FIS_AUTH_ERROR`/`BAD_CONFIG` en la vista previa.
  - **Colas Admin y Validaciones Pro:** acciones reales en `AdminV23QueuesScreen` (Aprobar/Rechazar verificaciones, Resolver disputas/RGPD, Marcar campaña push enviada), carga/resolución real de tabla `reports`, validación de coherencia DNI/NIE/CIF y saneamiento de valores numéricos en diario y plantillas.
  - **CI hermético:** pruebas JVM puras (`./gradlew :app:testDebugUnitTest`), escritura verificada de `app/google-services.json` en GitHub Actions y release `v1.5.0` con `OfiYa.apk` + SHA-256.

## Funciones principales
- **Europa & Catálogo:** Directorio `EuCountries` con guía fiscal/regulatoria por país (ES, FR, PT, IT, DE, BE, NL) y 300 oficios multilingües (`TradeCatalog`).
- **Herramientas Pro:** Cronómetro interactivo con cálculo en vivo (`InteractiveWorkTimerCard`), validador oficial de DNI/NIE/CIF y VAT europeo (`OfiYaV5Features`), cuenta atrás de caducidad de oferta (48 h), confirmación de trabajo/pago con código de 4 dígitos, exportación CSV (`OfiYaCsvExporter`) y PDF A4 (`OfiYaPdfGenerator`).
- **Mapa GPS MapLibre:** OpenFreeMap / OSM sin API key, ubicación real GPS con `FusedLocationProviderClient`, marcador azul, filtros dinámicos y estados en español.
- **Backend Supabase & Firebase:** Proyecto Supabase `knmbcwufwrbholirzlxa`, Google Sign-In vía Credential Manager y correo/contraseña, mensajería en tiempo real, Firebase Messaging (FCM) y Remote Config auto-update.
