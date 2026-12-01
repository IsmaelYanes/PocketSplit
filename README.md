# PocketSplit 📱💰

> Aplicación móvil nativa en Android desarrollada en Kotlin y Jetpack Compose para la gestión y división de gastos personales y compartidos.


## 🚀 1. Descripción del Proyecto

**PocketSplit** es una aplicación móvil desarrollada de forma nativa para la plataforma Android dentro de la asignatura **Programación de Aplicaciones Móviles Nativas (PAMN)** de la Escuela de Ingeniería Informática (ULPGC). Su objetivo principal es simplificar el control de las finanzas personales y compartidas, permitiendo a los usuarios registrar ingresos y gastos, categorizar transacciones, monitorizar el balance en tiempo real y gestionar grupos de gastos compartidos.

Este proyecto se ha estructurado bajo los estándares de desarrollo moderno en Android (*Modern Android Development* - MAD), empleando **Jetpack Compose** y **Material 3** para la interfaz de usuario declarativa, siguiendo el patrón arquitectónico **MVVM (Model-View-ViewModel)** y apostando por un funcionamiento ágil y sin dependencia obligatoria de red en su núcleo operativo.

---

## ✨ 2. Funcionalidades Principales

- **Autenticación y Acceso Rápido:** Pantalla inicial de inicio de sesión (`LoginScreen`) con opción de acceso como invitado para agilizar las pruebas y el uso inmediato sin barreras.
- **Panel Principal y Resumen Financiero (`HomeScreen`):** Visualización clara del estado económico del usuario, balance actualizado y accesos rápidos a las operaciones principales.
- **Gestión de Finanzas y Transacciones (`FinanceScreen`):** Registro de nuevos movimientos económicos (ingresos y gastos), asignación de categorías, descripción, fecha e historial detallado de transacciones.
- **Navegación Fluida:** Transición coherente entre pantallas mediante rutas tipadas (`Routes.kt`) y soporte para diseño adaptable (*Edge-to-Edge*, tema claro y oscuro).
- **Evolución Planificada (Trabajo Futuro):** Ampliación hacia gestión avanzada de grupos colaborativos, persistencia relacional extendida con Room y sincronización remota en la nube.

---

## 🏛️ 3. Arquitectura y Decisiones Técnicas

El diseño técnico de **PocketSplit** prioriza la separación de responsabilidades, la escalabilidad y la mantenibilidad del código:

- **Interfaz de Usuario Declarativa (UI):** Desarrollada íntegramente con **Jetpack Compose** y componentes de **Material 3**, garantizando consistencia visual, legibilidad, respuesta reactiva a las acciones del usuario y soporte nativo para modo oscuro/claro y *Edge-to-Edge*.
- **Patrón MVVM (Model-View-ViewModel):**
  - **Model:** Entidades del dominio (`Transaction`, `Category`, `User`) y capa de acceso a datos local (`PocketSplitDatabaseLocal`), responsable de estructurar y suministrar la información sin acoplamiento con la vista.
  - **ViewModel:** `FinanceViewModel` centraliza la lógica de negocio (alta de movimientos, filtrado por categorías y cálculo reactivo de balances) y expone el estado de forma observable mediante `StateFlow` / estados de Compose, evitando bloqueos en el hilo principal.
  - **View:** Pantallas compuestas (`LoginScreen`, `HomeScreen`, `FinanceScreen`) y componentes reutilizables (`Roundedlistitem`) que observan el estado expuesto por el `ViewModel` y delegan en él los eventos de interacción.
- **Navegación:** Implementada con **Jetpack Navigation Compose** (`Routes.kt`), desacoplando los destinos (`LOGIN`, `HOME`, `FINANCE`) en un único `NavHost` gestionado desde `MainActivity.kt`.

---

## 📂 4. Estructura del Repositorio y del Código Fuente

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
