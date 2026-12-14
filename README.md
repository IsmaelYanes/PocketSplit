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

## 10. Bibliografía y Recursos
- Librerías oficiales: AndroidX Core, Lifecycle ViewModel Compose, Jetpack Compose UI, Material 3, Room, Navigation Compose y Firebase BOM (Authentication & Cloud Firestore).
- Iconografía y recursos visuales: Material Icons / Material 3.
