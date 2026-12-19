# RoutineOS

**RoutineOS** es una aplicación Android (**Offline-First**) para diseñar rutinas personales, organizar tu agenda diaria y semanal, registrar métricas al completar tus actividades y recibir alarmas o recordatorios puntuales durante todo el día.

---

## Qué hace el producto

RoutineOS separa la **definición estructural** de tus hábitos de su **ejecución diaria**, organizando la app en cuatro espacios principales:

1. **Hoy (`Today`):** Tu panel de ejecución del día. Muestra tu progreso diario, la próxima actividad pendiente, una línea de tiempo jerárquica con sub-pasos desplegables, alertas de empalme entre horarios, creación rápida de tareas/recordatorios/bloques y captura de métricas al completar (por ejemplo, valores numéricos, texto o selectores definidos por ti).
2. **Agenda (`Planning`):** Vista semanal para revisar días pasados o futuros, mover bloques de horario (con detección previa de conflictos), gestionar excepciones del día, vaciar un **Backlog** de pendientes sin fecha y programar rutinas desde tu catálogo.
3. **Catálogo y Árbol de Rutinas (`Dashboard`):** Crea **Sistemas de Vida** (como *Salud*, *Carrera* o *Personal*), define rutinas con pasos y sub-pasos anidados, asigna reglas de horario (días fijos o frecuencia semanal) y configura qué metadatos quieres registrar en cada paso.
4. **Métricas (`Stats`) y Cuenta (`Account`):** Analiza tu tasa de cumplimiento, días activos, horas planificadas frente a ejecutadas y evolución histórica de tus métricas numéricas por día, semana, mes o año. Desde **Cuenta** puedes iniciar sesión, proyectar eventos del calendario del dispositivo (Google Calendar), elegir color de acento/alto contraste y configurar tus alarmas y check-ins diarios (`08:30`, `14:00` y `21:00`).

---

## Estado real del proyecto

- **Persistencia principal en dispositivo:** Todas las rutinas, jerarquías de pasos, reglas de horario, instancias diarias, ejecuciones, esquemas de métricas, notas, fechas límite, sistemas y pendientes se almacenan localmente en SQLite mediante **Room** (`RoutineOSDatabase`, versión `12`).
- **Preferencias persistentes:** El color de acento, el modo de alto contraste (`routine_theme_prefs`) y las preferencias de notificaciones/check-ins (`routine_notification_prefs`) se guardan en **DataStore Preferences**.
- **Autenticación y backend:** `AuthRepository` soporta inicio de sesión y registro con correo/contraseña contra `https://routineos-backend.onrender.com` (`/auth/login`, `/auth/register`, `/auth/logout`) e inicio de sesión con Google mediante **Credential Manager**.
- **Sincronización remota de datos:** El esquema v12 de Room incorpora campos preparatorios (`updatedAt`, `syncStatus`, `isDeleted`, `timezone`, `moduleType`), pero la sincronización bidireccional de rutinas/instancias con el backend aún no está implementada.
- **Datos simulados / pendientes en Cuenta:** `FakeAccountRepository` gestiona localmente los metadatos visuales del perfil de cuenta y las acciones de exportación JSON / purga en `AccountViewModel` muestran mensajes de confirmación sin escribir archivos externos ni purgar tablas de Room todavía.

---

## Stack tecnológico

- **Lenguaje y compilación:** Kotlin `2.2.10`, Java `11`, AGP `9.1.1`, Gradle `9.3.1`, KSP `2.2.10-2.0.2`.
- **SDKs:** `minSdk = 26`, `targetSdk = 36`, `compileSdk = 37`.
- **UI y navegación:** Jetpack Compose (BOM `2026.02.01`), Material 3, Material Icons Extended, Navigation Compose `2.8.8`, `enableEdgeToEdge()`.
- **Gráficas y tipografía:** Gráficas dibujadas con Jetpack Compose `Canvas` (`MetadataLineChart`, `FocusPieChart`, `TodayProgressCircle`) y tipografía nativa `FontFamily.SansSerif` / `FontFamily.Monospace`.
- **Arquitectura e inyección:** Clean Architecture + MVVM, **Hilt** (`2.60.1`) y `androidx.hilt:hilt-navigation-compose` (`1.4.0`).
- **Almacenamiento local:** **Room** (`2.8.4`), **DataStore Preferences** (`1.1.2`) y `SharedPreferences` para sesión de autenticación.
- **Segundo plano y alarmas:** **WorkManager** (`2.10.0`) + `hilt-work` (`1.2.0`), `AlarmManager`, `BroadcastReceiver` y `AlarmRingingActivity`.
- **Serialización y concurrencia:** `kotlinx-serialization-json:1.7.3`, Kotlin Coroutines & Flow (`1.10.1`).

---

## Funcionalidades implementadas

### 1. Hoy (`feature/today`)
- Línea de tiempo jerárquica del día actual (`GetHierarchicalTimelineUseCase`) con cálculo de progreso sobre hojas ejecutables.
- Tarjeta de **Próxima actividad** (`TodayNextActivityCard`) con acción rápida para completar.
- Detección de solapamientos e interrupciones (`ConflictDetectorUseCase` y `InterceptionContainer`) y simulación de movimiento antes de reprogramar (`SimulateMoveUseCase`).
- Creación rápida ad-hoc (`QuickAddDialog`) para **Actividad**, **Tarea** o **Recordatorio**, con horario, duración, fecha límite o alarma sonora.
- Captura de metadatos operacionales al completar (`CaptureMetadataSheet`) cuando la actividad o sus sub-pasos tienen esquema editable.
- Distribución automática de sub-nodos dentro de la ventana temporal del padre (`DistributeChildrenInWindowUseCase`) y editor de instancias espontáneas (`SpontaneousEditorSheet`).
- Banner de salud para solicitar permisos de notificaciones y alarmas exactas cuando faltan.

### 2. Agenda y Planificación (`feature/planning`)
- Selector semanal (`PlanningWeekHeader`) con salto a **Hoy** o a cualquier fecha mediante calendario (`DatePickerDialog`).
- Visualización por bloques programados, actividades sin hora asignada y excepciones del día (omitir, restaurar o mover).
- Panel de pendientes sin fecha (**Backlog**, `BacklogPanelSheet`) para crear tareas abiertas y asignarlas a un día concreto.
- Integración con el catálogo para añadir rutinas existentes directamente al día seleccionado o navegar a crear/editar definiciones.

### 3. Catálogo, Creación y Detalle (`feature/dashboard`)
- Organización por **Sistemas de Vida** (`LifeSystem`, con datos semilla iniciales en `DatabaseSeed`: *Salud*, *Carrera* y *Personal*).
- Árbol jerárquico recursivo de pasos (`ActivityNode`) con creación, edición, expansión y eliminación/restauración de ramas.
- Reglas de horario (`ScheduleRule`) por días fijos (`FIXED_DAYS`) o frecuencia flexible (`FLEXIBLE_FREQUENCY`), configurables a nivel de rutina o sub-paso (`SchedulingEditorSheet`).
- Editor de plantillas de métricas (`MetadataEditorSheet`) con campos `NUMBER`, `TEXT`, `BOOLEAN` y `SELECT` (tanto de contexto solo lectura como operacionales).

### 4. Estadísticas (`feature/stats`)
- Selector de periodo (`DAY`, `WEEK`, `MONTH`, `YEAR`).
- Cuadrícula de métricas clave: tasa de cumplimiento, días activos, carga planificada vs. tiempo ejecutado y compromisos a tiempo (`Deadlines`).
- Desglose de adherencia y enfoque (`FocusPieChart`, `AdherenceList`), evolución numérica de metadatos en `Canvas` (`MetadataLineChart`) y vistas de ritmo semanal, ciclo mensual y ciclo anual.

### 5. Notificaciones, Alarmas y Check-ins (`core/notification`, `core/alarm`)
- Ranuras independientes (`NotificationSchedulePlanner`) para **aviso anticipado** configurable (5, 10, 15 o 30 min) y **alerta/alarma a la hora exacta**, de modo que si el aviso previo ya pasó se conserva la notificación exacta.
- Alarmas con `AlarmManager.setAlarmClock`, audio continuo (`AlarmAudioPlayer`) y pantalla completa sobre bloqueo (`AlarmRingingActivity`).
- Notificaciones con diseño personalizado (`RemoteViews` compacto y expandido) y acciones directas para completar, posponer `+5 MIN` o detener alarma.
- **Check-ins diarios proactivos** a las `08:30` (mañana), `14:00` (mediodía) y `21:00` (cierre) con resumen del estado real del día (incluyendo recordatorios cuando el día está libre).
- Resincronización de recordatorios cada 6 horas vía `DailyRoutineSyncWorker` (WorkManager) y ante eventos `BOOT_COMPLETED`, `MY_PACKAGE_REPLACED` y `SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED`.
- Diagnóstico en vivo de permisos del sistema (`POST_NOTIFICATIONS`, `SCHEDULE_EXACT_ALARM`, `USE_FULL_SCREEN_INTENT`) y botón de notificación de prueba desde Cuenta.

### 6. Cuenta e Integraciones (`feature/account`, `data/calendar`)
- Pantalla de acceso (`ObsidianLoginScreen`) con inicio de sesión/registro por correo o Google Sign-In.
- Sincronización en segundo plano con el calendario local de Android/Google Calendar (`GoogleCalendarSyncManager` mediante `CalendarContract` y `ContentObserver`), proyectando eventos ocupados en la agenda y sus recordatorios.
- Selector de color de acento y modo de alto contraste (`ThemePreferencesManager`), ajustes de notificaciones y accesibilidad.

---

## Arquitectura y estructura del código

```text
app/src/main/java/com/alan/routineos/
├── MainActivity.kt               # Activity principal, navegación inferior y solicitud inicial de permisos
├── RoutineApp.kt                 # @HiltAndroidApp, configuración de HiltWorkerFactory y sync periódico
├── core/
│   ├── alarm/                    # AlarmRingingActivity y AlarmAudioPlayer
│   ├── designsystem/             # Tokens Obsidian (colores, tipografía, formas, espaciado) y componentes UI
│   ├── di/                       # TimeProvider (CoreModule)
│   ├── navigation/               # AppRoutes y AppNavHost
│   ├── notification/             # Planner, Scheduler, SyncCoordinator, DataStore prefs, Receiver y Worker
│   └── util/                     # Utilidades de tiempo
├── data/
│   ├── auth/                     # AuthRepository (backend propio + Credential Manager)
│   ├── calendar/                 # GoogleCalendarSyncManager (CalendarContract)
│   ├── di/                       # Módulos Hilt de Room, Repositorio y Casos de Uso
│   ├── local/                    # RoutineOSDatabase (v12), migraciones 5->12, DAOs, Entities y DatabaseSeed
│   ├── mapper/                   # Mappers Entidad <-> Dominio
│   └── repository/               # OfflineActivityRepository (implementación de ActivityRepository)
├── domain/
│   ├── model/                    # Modelos puros de dominio (ActivityDefinition, ActivityNode, ScheduleRule, etc.)
│   ├── repository/               # Interfaz ActivityRepository
│   └── usecase/                  # Motor de timeline jerárquico, conflictos, materialización, analítica y validación
└── feature/
    ├── account/                  # Perfil, login, preferencias de tema/notificaciones y calendario
    ├── dashboard/                # Catálogo de rutinas, creación y detalle en árbol
    ├── planning/                 # Planificación semanal, backlog y vinculación contextual
    ├── stats/                    # Métricas, ritmo semanal, ciclos y gráficas de metadatos
    └── today/                    # Timeline del día actual, ejecución y captura de metadatos
```

---

## Base de datos local (`Room` v12)

Entidades registradas en `RoutineOSDatabase`:
- `activity_definitions` (`ActivityDefinitionEntity`)
- `activity_nodes` (`ActivityNodeEntity`)
- `activity_executions` (`ActivityExecutionEntity`)
- `schedule_rules` (`ScheduleRuleEntity`)
- `schedule_exceptions` (`ScheduleExceptionEntity`)
- `daily_instances` (`DailyInstanceEntity`)
- `metadata_schemas` (`MetadataSchemaEntity`)
- `systems` (`SystemEntity`)
- `backlog_items` (`BacklogItemEntity`)
- `deadlines` (`DeadlineEntity`)
- `notes` (`NoteEntity`)

Los esquemas exportados se encuentran en `app/schemas/` (versiones `1` a `10` y `12`).

---

## Permisos declarados (`AndroidManifest.xml`)

- `POST_NOTIFICATIONS` — Mostrar avisos y check-ins en bandeja.
- `SCHEDULE_EXACT_ALARM` — Programar recordatorios y alarmas puntuales.
- `USE_FULL_SCREEN_INTENT` — Desplegar `AlarmRingingActivity` sobre la pantalla bloqueada.
- `VIBRATE` y `WAKE_LOCK` — Respuesta háptica y activación en alarmas.
- `RECEIVE_BOOT_COMPLETED` — Reprogramar recordatorios y check-ins tras reiniciar el dispositivo.
- `READ_CALENDAR` — Leer eventos del calendario del dispositivo (`GoogleCalendarSyncManager`).
- `INTERNET` — Comunicación con el servidor de autenticación y verificación de credenciales.

---

## Compilación y pruebas

### Requisitos previos
- JDK 11 o superior.
- Android SDK configurado (`compileSdk 37` / `targetSdk 36`).

### Comandos útiles

```bash
# Ejecutar pruebas unitarias JVM (lógica de dominio, timeline, mappers, ViewModels y notificaciones)
./gradlew :app:testDebugUnitTest

# Ejecutar pruebas instrumentadas de Room y repositorio (requiere dispositivo/emulador conectado)
./gradlew :app:connectedDebugAndroidTest

# Compilar APK de depuración
./gradlew assembleDebug
```

> **Pruebas existentes:**
> - `app/src/test/java/com/alan/routineos/` — pruebas unitarias JVM de dominio, mappers, `TodayViewModel`, `PlanningViewModel`, `ActivityDetailViewModel` y `NotificationSchedulePlannerTest`.
> - `app/src/androidTest/java/com/alan/routineos/` — pruebas instrumentadas para `RoutineOSDatabase`, migraciones de esquema, persistencia de borrado lógico e integridad de `OfflineActivityRepository`.

---

## Documentación técnica interna

El repositorio incluye documentación histórica de arquitectura, auditorías e invariantes en:
- `Documentation/` (auditorías y guías de sistema de diseño)
- `app/src/main/java/com/alan/routineos/documentation/` (alcance, invariantes, estado de ingeniería y roadmap interno)
