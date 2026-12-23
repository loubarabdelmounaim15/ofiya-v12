# OfiYa (Europa / España) — Marketplace de Profesionales y Oficios (v1.10.0)

Aplicación Android nativa (Kotlin + Jetpack Compose, `applicationId = com.aistudio.ofiya.kxmpzq`, versión `1.10.0` / `versionCode = 12`).

## Release (v1.10.0)
- **Secuencia de versiones:** `1.0` (`2`) → `1.1` (`3`) → `1.2.0` (`4`) → `1.3.0` (`5`) → `1.4.0` (`6`) → `1.5.0` (`7`) → `1.6.0` (`8`) → `1.7.0` (`9`) → `1.8.0` (`10`) → `1.9.0` (`11`) → **`1.10.0` (`12`)** (manteniendo `applicationId = com.aistudio.ofiya.kxmpzq`).
- **Actualización directa sobre v1.9.0:** `.github/workflows/build-apk.yml` conserva byte a byte la clave de firma permanente (`SHA-1: 50:8F:4A:D1:81:36:C3:20:9B:64:00:1C:84:F2:A8:60:D3:F2:7E:42`, `SHA-256: BE:71:F2:63:86:38:79:4D:F9:53:D9:A8:45:95:3E:5C:88:BF:08:30:89:07:69:9A:83:F5:7F:FA:FF:72:77:FC`), por lo que v1.10.0 actualiza encima de v1.9.0 sin desinstalar.
- **Novedades en v1.10.0:**
  - **CrashGuard & Gestión de Errores Resiliente:** UncaughtExceptionHandler global que captura fallos sin perder datos ni exponer trazas al usuario; al reiniciar la app muestra un aviso sereno de recuperación con opción de descarte (`strings.crashRecoveredBanner`).
  - **Optimización R8 & Reducción de APK:** `isMinifyEnabled = true` y `isShrinkResources = true` configurados con reglas `proguard-rules.pro` exhaustivas para modelos con `@Keep`, Corrutinas, MapLibre, Moshi, Retrofit y Firebase Messaging.
  - **Clustering y Filtro por Radio en MapLibre (`MapClusterHelper`):** Agrupación geográfica inteligente según nivel de zoom (`strings.mapClusterGroupLabel`) y chips interactivos de filtrado por distancia (Toda España, 10 km, 25 km, 50 km, 100 km) calculados mediante la fórmula del semiverseno (Haversine).
  - **Expansión de Sinónimos Coloquiales en Español (`TradeCatalog`):** Diccionario integrado de términos y averías comunes del hogar (gotera, caldera, cisterna, enchufe, cerradura, aire acondicionado, etc.) con búsqueda insensible a acentos y mayúsculas.
  - **Disponibilidad y Turnos Semanales Pro:** Selector en el panel del profesional para activar y configurar turnos de atención (Mañana, Tarde, Urgencias 24h) reflejados en su perfil público.
  - **Recordatorios de Solicitudes y Fotos en Reseñas:** Botón de un toque para enviar recordatorios en solicitudes pendientes (`strings.sendReminderBtn`) e integración del Android Photo Picker (`PickVisualMedia`) en el diálogo de valoración para adjuntar fotografías del trabajo realizado.
  - **Factura y Presupuesto Oficial en PDF (`OfiYaPdfGenerator`):** Numeración reglamentaria de factura (`Nº YYYYMM-XXXX`), desglose del 21% de IVA (Base Imponible, Cuota de IVA, Total Estimado) y nota legal de cumplimiento con el Real Decreto Legislativo 1/2007 (defensa de consumidores y usuarios).
  - **Programación de Notificaciones Push y Vista Previa Admin:** Opciones de planificación (Inmediato, +1 hora, Mañana 09:00) y tarjeta de previsualización en vivo (`strings.pushPreviewTitle`) con el formato nativo de notificación en el panel de administración.
  - **Paridad Multilingüe Completa:** 100% de cobertura en las 4 lenguas soportadas: Español (por defecto), Catalán, Inglés y Francés.
  - **CI & Pruebas JVM:** Tests unitarios en `ExampleUnitTest.kt` que validan `VERSION_CODE == 12`, `VERSION_NAME == "1.10.0"`, la permanencia de la clave de firma, `CrashGuard`, `MapClusterHelper`, sinónimos de `TradeCatalog`, cálculos de IVA 21% y paridad de cadenas.
- **Hoja de ruta v1.11.0:** Pruebas de campo en dispositivo físico con conexión móvil real (carga de teselas vectoriales OpenFreeMap, precisión GPS en exteriores, login biométrico Credential Manager con huella dactilar, recepción push FCM con app en segundo plano y compatibilidad del instalador de actualización APK entre versiones).

## Funciones principales
- **Europa & Catálogo:** Directorio `EuCountries` con guía fiscal/regulatoria por país (ES, FR, PT, IT, DE, BE, NL) y 300 oficios multilingües (`TradeCatalog`) con glyphs Canvas personalizados (`CustomTradeGlyphs`).
- **Herramientas Pro:** Cronómetro interactivo (`InteractiveWorkTimerCard`), validador oficial de DNI/NIE/CIF, IBAN ISO 13616 y VAT europeo (`OfiYaV5Features`), cuenta atrás de oferta (48 h), confirmación de trabajo/pago con código de 4 dígitos, exportación CSV (`OfiYaCsvExporter`) y PDF A4 con IVA 21% (`OfiYaPdfGenerator`).
- **Mapa GPS MapLibre:** OpenFreeMap / OSM sin API key, ubicación real GPS con `FusedLocationProviderClient`, marcador azul, clustering geográfico, filtros de radio y estados en español.
- **Backend Supabase & Firebase:** Proyecto Supabase `knmbcwufwrbholirzlxa`, Google Sign-In vía Credential Manager y correo/contraseña, mensajería en tiempo real, Firebase Messaging (FCM) y Remote Config auto-update.
