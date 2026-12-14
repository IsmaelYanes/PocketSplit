# PocketSplit

## 1. Descripción

> **PocketSplit** es una aplicación móvil nativa desarrollada en Kotlin y Jetpack Compose para Android cuyo cometido es simplificar el control de las finanzas personales y compartidas, permitiendo a los usuarios registrar ingresos y gastos, categorizar transacciones (con soporte para categorías personalizadas), monitorizar balances en tiempo real con saldo inicial, visualizar estadísticas bursátiles avanzadas y gestionar grupos de gastos compartidos con liquidaciones automáticas.

**Desarrollada por:**
- David Delgado Romero
- Néstor Lucas Déniz González
- Ismael Pérez Yanes

Este proyecto se ha desarrollado siguiendo estrictamente el patrón arquitectónico **MVVM (Model-View-ViewModel)**, arquitectura limpia offline-first, persistencia robusta con Room, sincronización en la nube con Firebase (Authentication y Cloud Firestore), y altos estándares de accesibilidad y diseño Material 3.

---

## 2. Funcionalidades y características principales

- **Autenticación Segura y Acceso Rápido:** Pantalla de inicio de sesión y registro mediante Firebase Authentication (`Loginscreen.kt`), con opción de acceso como invitado para pruebas inmediatas sin barreras.
- **Panel Principal y Resumen Financiero (`Homescreen.kt`):** Visualización clara del estado económico del usuario, gestión de múltiples cuentas personales y grupos compartidos, y balance actualizado.
- **Gestión de Transacciones y Finanzas (`FinanceScreen.kt`):** Registro de ingresos y gastos con selector deslizante (segmented toggle), asignación de categorías predefinidas o personalizadas (*"Otros"* con texto editable), selección de fechas (actuales o anteriores) y capacidad de **editar y eliminar movimientos** en tiempo real.
- **Módulo de Estadísticas y Análisis Avanzado (`StatisticsScreen.kt`):**
  - **Resumen con Filtros Multidimensionales:** Filtrado por cuenta, tipo, categoría, mes/periodo, día exacto, rango de fechas y umbrales de importe (`>€` / `<€`).
  - **Evolución Bursátil (Gráfica de Líneas):** Gráfica interactiva estilo índice financiero dibujada con Canvas (`StockLineChart`) que compara la evolución temporal de ingresos frente a gastos.
  - **Comparativa Unificada:** Módulo de comparación lado a lado entre periodos (meses), categorías y cuentas de forma independiente.
  - **Simulador de Datos:** Botón para generar automáticamente datos de prueba realistas para los últimos 12 meses.
- **Gestión de Grupos Compartidos (`GroupFinanceScreen.kt`):** Participantes activos e inactivos, gastos compartidos con múltiples métodos de reparto (partes iguales, importes exactos, porcentajes y cuotas), cálculo de saldos y sugerencias automáticas de pago para liquidación de deudas.
- **Navegación Fluida:** Transición coherente entre pantallas mediante rutas tipadas (`Routes.kt`) y soporte para diseño adaptable (*Edge-to-Edge*, tema claro y oscuro con Material 3).

### 2.1 Pantallas y navegación

La navegación usa **Jetpack Navigation Compose** (`Routes.kt`) y una barra inferior (`BottomNavigationBar`) con los tres destinos principales: **Inicio**, **Informes** y **Ajustes**.

| Ruta | Pantalla | Función |
|---|---|---|
| `login` | `LoginScreen` | Inicio de sesión, registro con confirmación de contraseña o acceso sin cuenta |
| `home` | `HomeScreen` | Resumen de finanzas y grupos, y bandeja de invitaciones |
| `finance/{financeId}` | `FinanceScreen` / `GroupFinanceScreen` | Movimientos y balance. En grupos: gastos, saldos y liquidaciones |
| `statistics` | `StatisticsScreen` | Informes de ingresos y gastos en tres pestañas: **Resumen** (totales y desglose por categorías, con filtros), **Evolución** (gráfico de líneas en un periodo) y **Comparativa** (entre periodos, categorías o finanzas) |
| `settings` | `SettingsScreen` | Ajustes generales |
| `settings_account` | `AccountScreen` | Gestión de la cuenta |
| `settings_appearance` | `AppearanceScreen` | Tema, colores y apariencia |
| `settings_accesibility` | `AccesibilityScreen` | Accesibilidad: contraste, escala de texto y reducción de movimiento |

---

## 3. Arquitectura y Decisiones Técnicas

- **Interfaz de Usuario Declarativa (UI):** Desarrollada íntegramente con **Jetpack Compose** y componentes de **Material 3**, garantizando consistencia visual, legibilidad, respuesta reactiva a las acciones del usuario y soporte nativo para modo oscuro/claro y *Edge-to-Edge*.
- **Patrón MVVM (Model-View-ViewModel):**
  - **Model:** Entidades del dominio (`Finance`, `FinanceTransaction`, `GroupParticipant`, `SharedExpense`, `User`) y capa de persistencia local con Room (`PocketSplitDatabase`).
  - **ViewModel:** ViewModels especializados (`FinanceViewModel`, `StatisticsViewModel`, `GroupFinanceViewModel`, `AuthViewModel`, `SettingsViewModel`) que centralizan la lógica de negocio y exponen estados observables mediante Flows y StateFlows.
  - **View:** Pantallas compuestas (`LoginScreen`, `HomeScreen`, `FinanceScreen`, `StatisticsScreen`, `GroupFinanceScreen`, `SettingsScreen`) y componentes reutilizables que observan el estado reactivo.
- **Persistencia Offline-First & Sincronización Remota:**
  - Base de datos local **Room** con migraciones robustas (`MIGRATION_1_2` hasta `MIGRATION_5_6`).
  - Sincronización bidireccional en segundo plano con **Cloud Firestore** y `WorkManager` mediante `SyncRepository` y `FinanceRemoteDataSource`.

---

## 4. Estructura del Repositorio y del Código Fuente

El código fuente se encuentra organizado bajo el paquete principal `com.develop.pocketsplit`:

```text
app/src/main/java/com/develop/pocketsplit/
│
├── MainActivity.kt                 # Actividad principal y punto de entrada de la navegación (NavHost)
├── PocketSplitApp.kt               # Clase Application (inicialización de base de datos y sincronización)
│
├── data/
│   ├── local/                      # DAOs de Room (FinanceDao, FinanceTransactionDao, GroupExpenseDao, etc.)
│   ├── remote/                     # Fuentes de datos remotas de Firebase Firestore
│   ├── repository/                 # Repositorios de dominio (Auth, Finance, Transaction, Group, Sync)
│   └── sync/                       # Scheduler y Workers para sincronización en segundo plano
│
├── domain/                         # Lógica de cálculo de saldos y asignación de gastos compartidos
│
├── model/                          # Entidades de datos (Finance, FinanceTransaction, Category, User, etc.)
│
├── ui/
│   ├── components/                 # Diálogos modales (creación/edición de transacciones, grupos, etc.)
│   ├── navigation/                 # Rutas de navegación centralizadas (Routes.kt)
│   ├── screen/                     # Pantallas principales (HomeScreen, FinanceScreen, StatisticsScreen, etc.)
│   ├── theme/                      # Temas, colores, contrastes y tipografías Material 3
│   └── viewmodel/                  # ViewModels reactivos (FinanceViewModel, StatisticsViewModel, etc.)
│
└── util/                           # Utilidades de formato de moneda (Euro) y validaciones
```

---

## 5. Modelos de Datos y Persistencia (Room & Firestore)

- **Cuentas (Finance):** Almacena cuentas personales o grupos compartidos, con su nombre, saldo inicial y estado de sincronización.
- **Transacciones (FinanceTransaction):** Registra cada movimiento con ID único, identificador de cuenta, importe en céntimos (`Long`), tipo (`INCOME` / `EXPENSE`), descripción, categoría (soporta nombres personalizados), fecha, propietario y estado de sincronización.
- **Gastos Compartidos (SharedExpense & ExpenseShares):** Gestiona los gastos de grupo, pagadores, beneficiarios y métodos de reparto flexibles.

---

## 6. Requisitos del Sistema y Entorno de Desarrollo
Para compilar, ejecutar y reproducir este proyecto en un entorno local se requiere:

- **IDE:** Android Studio (Koala, Ladybug o superior).
- **Sistema de Construcción:** Gradle con Android Gradle Plugin (AGP) y Kotlin DSL.
- **Lenguaje y JDK:** Kotlin con JDK 17 o superior.
- **SDK de Android:**
  - `compileSdk`: 35
  - `targetSdk`: 35
  - `minSdk`: 26 (Android 8.0 Oreo o superior)

---

## 7. Instrucciones de Instalación y Ejecución

1. Clonar el repositorio y seleccionar la rama correspondiente:
   ```bash
   git clone https://github.com/IsmaelYanes/PocketSplit.git
   cd PocketSplit
   git checkout develop
   ```
2. Sincronizar dependencias con Gradle en Android Studio (`Sync Project with Gradle Files`).
3. Ejecutar la aplicación conectando un dispositivo físico o emulador Android (API 26 o superior).

### 7.1 Configuración de Firebase

PocketSplit usa **Firebase Authentication** y **Cloud Firestore**. Por motivos de seguridad, el archivo `google-services.json` real no se incluye en el repositorio (está excluido en `app/.gitignore`). Para probar la funcionalidad completa hay que crear un proyecto de Firebase propio. Sin él, la aplicación compila y funciona en local (finanzas individuales sin cuenta), pero el registro, el inicio de sesión, la sincronización y los grupos compartidos no estarán disponibles.

En `app/google-services.json.example` hay una plantilla con valores ficticios que muestra la estructura esperada del archivo.

#### Pasos

1. **Crear el proyecto.** En la [consola de Firebase](https://console.firebase.google.com), pulsar *Crear un proyecto de Firebase nuevo* y asignarle el nombre `pocketsplit`. Desactivar *Habilitar Gemini en Firebase* y *Habilitar Google Analytics para este proyecto*, y pulsar *Crear proyecto*.
2. **Registrar la aplicación Android.** En *Configuración > General*, en el apartado *Tus apps*, seleccionar la plataforma **Android** e introducir el nombre de paquete `com.develop.pocketsplit`.
3. **Descargar `google-services.json`.** En *Configuración > General > Tus apps*, descargar el archivo y copiarlo en la carpeta `app/` del proyecto (`app/google-services.json`). No debe subirse a Git.
4. **Activar la autenticación.** En *Authentication > Método de acceso*, añadir como proveedor **Correo electrónico/contraseña**.
5. **Crear la base de datos.** En *Firestore Database > Crear base de datos*, elegir una ubicación y el **modo producción**, para que las reglas sean restrictivas desde el principio.
6. **Publicar las reglas de seguridad.** En *Firestore Database > Reglas*, pegar el contenido de [`firestore.rules`](firestore.rules) y pulsar *Publicar*.
7. **Sincronizar y ejecutar.** Comprobar que `app/google-services.json` existe, sincronizar Gradle (*Sync Project with Gradle Files*) y ejecutar la aplicación.

> **Importante:** el archivo `google-services.json` debe estar en `app/` para que Firebase funcione. Si falta, la aplicación compila, pero las funciones de Firebase fallan en ejecución.

#### Verificación de la conexión

1. **Registrar un usuario** desde la pantalla de acceso. Debe aparecer en *Authentication > Usuarios*.
2. **Crear una finanza con un movimiento.** Tras unos segundos, con conexión activa, debe aparecer en *Firestore > `users/{uid}/finances`*.
3. **Crear un grupo compartido,** invitar a un usuario registrado y aceptar la invitación desde su cuenta. Deben aparecer los documentos en las colecciones `groups` e `invitations`.

---

## 8. Estrategia de Pruebas y Validación

El proyecto cuenta con un conjunto exhaustivo de pruebas unitarias y de integración (`app/src/test` y `app/src/androidTest`):
- Validación de repositorios de finanzas, transacciones y grupos.
- Comprobación de migraciones de base de datos Room.
- Pruebas de asignación de gastos compartidos y cálculo de balances de deudas.
---
---

## 9. Organización del equipo y reparto de responsabilidades

El trabajo se ha organizado mediante un tablero de Trello y ramas de funcionalidad en GitHub.

Por requisito de la asignatura se ha asignado un Alumno X a cada participante del equipo, las presentes referencias en la memoria a estos Alumnos corresponden a los siguientes: 

- Alumno A = David Delgado Romero

- Alumno B = Néstor Lucas Déniz González

- Alumno C = Ismael Pérez Yanes

Con esta clarificación, el reparto de aportaciones principales ha sido el siguiente:

| Integrante               | Aportaciones principales |
|--------------------------|---|
| **David Delgado Romero** | • Diseño de mockups (gestión de gastos grupales, inicio/registro de sesión y ajustes)<br>• Diseño inicial de las pantallas de ajustes (`SettingsScreen`) y estadísticas (`StatisticsScreen`)<br>• Barra de navegación inferior<br>• Persistencia de finanzas individuales con Room<br>• Creación de la pantalla de grupos de gastos compartidos y liquidaciones<br>• Tests para las funcionalidades implementadas<br>• Desarrollo de la memoria |
| **Néstor Lucas Déniz González**             | • Diseño de mockups (pantalla de inicio, gestión de gastos individuales y análisis de ingresos/gastos)<br>• Diseño inicial de las pantallas de inicio/registro de sesión (`LoginScreen`) y principal (`HomeScreen`)<br>• Navegabilidad entre pantallas (`Routes.kt`)<br>• Inicialización de la base de datos local (Room)<br>• CRUD de finanzas<br>• Inicialización y gestión de Firebase (Firestore, Firebase Authentication…)<br>• CRUD de usuarios con Firebase Authentication<br>• Sincronización con Firestore y WorkManager<br>• Sincronización de grupos compartidos e invitaciones por correo con Firestore<br>• Preferencias de apariencia y accesibilidad<br>• Tests para las funcionalidades implementadas<br>• Desarrollo de la memoria |
| **Ismael Pérez Yanes**             | • Estructura inicial del proyecto<br>• Diseño inicial de la pantalla de gestión de gastos individuales<br>• Gestión de gastos individuales sin persistencia<br>• Desarrollo de la pantalla de gráficas e informes<br>• `README.md` del repositorio<br>• Desarrollo de la memoria |

### 9.1 Flujo de trabajo y pull requests significativas

El desarrollo se ha integrado mediante ramas de funcionalidad y *pull requests* hacia `develop`, con commits descriptivos que siguen la convención de prefijos (`feat`, `fix`, `refactor`, `chore`, `docs`). La rama `main` conserva la versión estable.

| PR | Título | Qué aporta |
|---|---|---|
| [#5](https://github.com/IsmaelYanes/PocketSplit/pull/5) | CRUD de finanzas | Persistencia local con Room: creación, renombrado y eliminación de finanzas |
| [#6](https://github.com/IsmaelYanes/PocketSplit/pull/6) | `feat(finance)`: cuentas individuales y movimientos persistentes | Movimientos de ingresos y gastos persistidos, con balance y detección de desbordamiento |
| [#10](https://github.com/IsmaelYanes/PocketSplit/pull/10) | `feat(groups)`: refresh shared finance screens | Pantallas de gastos compartidos y liquidaciones en grupos |
| [#12](https://github.com/IsmaelYanes/PocketSplit/pull/12) | Merge de `Feature/sincronizar gastos compartidos usuarios` | Sincronización de grupos compartidos con Firestore e invitaciones por correo |
| [#16](https://github.com/IsmaelYanes/PocketSplit/pull/16) | Merge desvincular usuario | Desvinculación del usuario de su participante al abandonar un grupo |
| [#17](https://github.com/IsmaelYanes/PocketSplit/pull/17) | `feat(ui)`: refresh individual finance screen | Rediseño de la pantalla de finanzas individuales |

## 10. Bibliografía y Recursos
- Librerías oficiales: AndroidX Core, Lifecycle ViewModel Compose, Jetpack Compose UI, Material 3, Room, Navigation Compose y Firebase BOM (Authentication & Cloud Firestore).
- Iconografía y recursos visuales: Material Icons / Material 3.
