# PocketSplit

## 1. Descripción

> Es una aplicación móvil nativa desarrollada en Kotlin y Jetpack Compose para Android cuyo cometido es simplificar el control de las finanzas personales y compartidas, permitiendo a los usuarios registrar ingresos y gastos, categorizar transacciones, monitorizar el balance en tiempo real y gestionar grupos de gastos compartidos.

**Desarrollada por:**
- Ismael Pérez Yanes

Este proyecto se ha desarrollado siguiendo el patrón arquitectónico **MVVM (Model-View-ViewModel)** y estándares de accesibilidad, además de que parte de las funcionalidades, sobre todo las individuales, se pueden ejecutar sin dependencia obligatoria de red (*offline-first*).

---

## 2. Funcionalidades y características principales

- **Autenticación y Acceso Rápido:** Pantalla inicial de inicio de sesión (`Loginscreen.kt`) con opción de acceso como invitado para agilizar las pruebas y el uso inmediato sin barreras.
- **Panel Principal y Resumen Financiero (`Homescreen.kt`):** Visualización clara del estado económico del usuario, balance actualizado y accesos rápidos a las operaciones principales.
- **Gestión de Finanzas y Transacciones (`FinanceScreen.kt`):** Registro de nuevos movimientos económicos (ingresos y gastos), asignación de categorías, descripción, fecha e historial detallado de transacciones respaldado por `FinanceViewModel`.
- **Navegación Fluida:** Transición coherente entre pantallas mediante rutas tipadas (`Routes.kt`) y soporte para diseño adaptable (*Edge-to-Edge*, tema claro y oscuro con Material 3).
- **Evolución Planificada (Trabajo Futuro):** Ampliación hacia gestión avanzada de grupos colaborativos, persistencia relacional extendida y sincronización remota.

---

## 3. Arquitectura y Decisiones Técnicas

- **Interfaz de Usuario Declarativa (UI):** Desarrollada íntegramente con **Jetpack Compose** y componentes de **Material 3**, garantizando consistencia visual, legibilidad, respuesta reactiva a las acciones del usuario y soporte nativo para modo oscuro/claro y *Edge-to-Edge*.
- **Patrón MVVM (Model-View-ViewModel):**
  - **Model:** Entidades del dominio (`Transaction`, `Category`, `User`) y capa de acceso a datos local (`PocketSplitDatabaseLocal`), responsable de estructurar y suministrar la información sin acoplamiento con la vista.
  - **ViewModel:** `FinanceViewModel` centraliza la lógica de negocio (alta de movimientos, filtrado por categorías y cálculo reactivo de balances) y expone el estado de forma observable mediante estados de Compose (`mutableStateOf`), evitando bloqueos en el hilo principal.
  - **View:** Pantallas compuestas (`LoginScreen`, `HomeScreen`, `FinanceScreen`) y componentes reutilizables (`Roundedlistitem`) que observan el estado expuesto por el `ViewModel` y delegan en él los eventos de interacción.
- **Navegación:** Implementada con **Jetpack Navigation Compose** (`Routes.kt`), desacoplando los destinos (`LOGIN`, `HOME`, `FINANCE`) en un único `NavHost` gestionado desde `MainActivity.kt`.


## 4. Estructura del Repositorio y del Código Fuente

El código fuente se encuentra organizado bajo el paquete principal `com.develop.pocketsplit`:

```text
app/src/main/java/com/develop/pocketsplit/
│
├── MainActivity.kt                 # Actividad principal y punto de entrada de la navegación (NavHost)
│
├── data/
│   └── PocketSplitDatabaseLocal.kt # Capa de datos local en memoria para el MVP (listas y métodos auxiliares)
│
├── model/
│   ├── Category.kt                 # Entidad de categoría financiera (Ingreso / Gasto)
│   ├── Transaction.kt              # Entidad de transacción (ID, importe, fecha, descripción, categoría)
│   └── User.kt                     # Entidad de usuario y perfil activo
│
├── ui/
│   ├── components/
│   │   └── Roundedlistitem.kt      # Componentes reutilizables de UI (tarjetas y elementos de lista redondeados)
│   ├── navigation/
│   │   └── Routes.kt               # Definición centralizada de rutas de navegación (LOGIN, HOME, FINANCE)
│   ├── screen/
│   │   ├── FinanceScreen.kt        # Pantalla de gestión de finanzas e historial de transacciones
│   │   ├── Homescreen.kt           # Panel principal / Resumen del balance financiero
│   │   └── Loginscreen.kt          # Pantalla de inicio de sesión / acceso como invitado
│   ├── theme/
│   │   ├── Color.kt                # Paleta de colores de la aplicación (Material 3)
│   │   ├── Theme.kt                # Definición del tema visual y soporte claro/oscuro
│   │   └── Type.kt                 # Jerarquía tipográfica y estilos de texto
│   └── viewmodel/
│       └── FinanceViewModel.kt     # ViewModel para la gestión de estado reactivo y lógica de negocio

```

## 5. Modelos de Datos y Persistencia

Para esta fase del desarrollo, la persistencia y gestión de datos se resuelve de forma local mediante PocketSplitDatabaseLocal, permitiendo un funcionamiento completo sin conexión a Internet:

Usuarios (User): Almacena la información básica del perfil de usuario y el estado de la sesión activa.

Categorías (Category): Clasifica los movimientos económicos diferenciando su naturaleza (INCOME para ingresos / EXPENSE para gastos).

Transacciones (Transaction): Registra cada operación con identificador único (UUID), importe numérico, fecha (LocalDate), categoría asociada y descripción textual.

Nota de diseño: Se ha priorizado una estructura local limpia y desacoplada para validar primero el flujo completo de usuario y la lógica financiera antes de incorporar motores de persistencia adicionales (como Room o servicios externos).

## 6. Requisitos del Sistema y Entorno de Desarrollo
Para compilar, ejecutar y reproducir este proyecto en un entorno local se requiere:

IDE: Android Studio (Koala, Ladybug o superior).

Sistema de Construcción: Gradle 9.2.1 con Android Gradle Plugin (AGP 9.2.1) y Kotlin DSL (build.gradle.kts / libs.versions.toml).

Lenguaje y JDK: Kotlin 2.2.10 con JDK 17 o superior.

SDK de Android:

compileSdk: 35

targetSdk: 35

minSdk: 24 (Android 7.0 Nougat o superior)

## 7. Instrucciones de Instalación y Ejecución

Iniciar una terminal.

Clonar el repositorio:

git clone [https://github.com/tu-usuario/PocketSplit.git](https://github.com/tu-usuario/PocketSplit.git)
cd PocketSplit

Seleccionar la rama:

git checkout develop

Sincronizar dependencias con Gradle:

Esperar a que Android Studio descargue las librerías definidas en libs.versions.toml y finalice la sincronización (Sync Project with Gradle Files).

Comprobar en Tools > SDK Manager que la plataforma Android API 35 esté instalada.

Ejecutar la aplicación:

Conectar un dispositivo físico Android con depuración USB activada o iniciar un emulador (AVD) con API 24 o superior.

Pulsar Run 'app' ▶ en la barra superior de Android Studio.

## 8. Capturas de Pantalla

(Imágenes de referencia de las interfaces principales)

Pantalla de Acceso (Loginscreen.kt): Autenticación e inicio rápido.

Panel Principal (Homescreen.kt): Resumen de cuentas y navegación.

Gestión Financiera (FinanceScreen.kt): Registro de ingresos, gastos y balance en tiempo real.

## 9. Estrategia de Pruebas y Validación

El proyecto cuenta con pruebas manuales sobre emulador/dispositivo y estructura preparada para pruebas automatizadas:

Validación Funcional y Casos Límite: Verificación del flujo completo de inicio de sesión, realización de ingresos y gastos, actualización automática del balance y control de entradas inválidas (importes vacíos o negativos).

Pruebas Unitarias (app/src/test): Validación de lógica de negocio y cálculos financieros en ExampleUnitTest.kt.

Pruebas Instrumentadas (app/src/androidTest): Comprobación de renderizado e interacción de componentes Jetpack Compose en ExampleInstrumentedTest.kt.

## 10. Gestión del Proyecto y Flujo de Trabajo

Control de Versiones (GitHub): Desarrollo incremental mediante ramas de trabajo individuales, integración continua hacia la rama de desarrollo (develop) y estabilización en la rama principal (main).

Desarrollo de Mockups/Bocetos (Figma): Desarrollo y planificación de IU de la app.

Tablero de Seguimiento (Trello): Planificación mediante tareas organizadas por etapas de desarrollo.

<img width="1919" height="806" alt="image" src="https://github.com/user-attachments/assets/edd2d7ae-e907-4135-8bde-f6bca2102339" />


## 11. Bibliografía y Recursos
Librerías oficiales: AndroidX Core, Lifecycle ViewModel Compose, Jetpack Compose UI, Material 3 y Navigation Compose (distribuidas bajo licencia Apache License 2.0).

Servicios externos: Actualmente no se utilizan credenciales ni claves privadas de servicios externos. No se incluyen secretos ni archivos de configuración sensibles en el repositorio.

Iconografía y recursos visuales: Iconos estándar de Material Icons / Material 3 incluidos en el SDK de Jetpack Compose.
