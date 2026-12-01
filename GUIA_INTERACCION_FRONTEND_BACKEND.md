# Guía de Interacción Frontend (Android) ↔ Backend (Microservicios)

**Proyecto: OYL Frutos Secos**

Esta guía explica en detalle cómo funciona la comunicación entre la aplicación móvil Android (Frontend) y los microservicios Spring Boot en Docker (Backend), y **cómo puedes monitorear y demostrar esta interacción en tiempo real** (en Android Studio, Docker, DBeaver y Postman) para revisiones o presentaciones académicas.

---

## 1. Diagrama de Arquitectura y Flujo de Datos

```
+---------------------------------------------------------------------------------+
|                              APP ANDROID (EMULADOR)                             |
|                                                                                 |
|   [ Pantallas Compose ] (Login, Catálogo, Carrito, Confirmación, Mis Pedidos)   |
|            │                                                                    |
|            ▼                                                                    |
|   [ ViewModels & Repositorios ] (Estrategia Híbrida: Backend + Caché Room)      |
|            │                                                                    |
|            ├── (Conexión exitosa) ──► [ ApiClient (Retrofit + OkHttp BODY) ]     |
|            │                                            │                       |
|            └── (Offline / Fallback) ──► [ SQLite Room ] │ (HTTP REST)          |
+─────────────────────────────────────────────────────────┼───────────────────────+
                                                          │ http://10.0.2.2:8080
                                                          ▼
+─────────────────────────────────────────────────────────────────────────────────+
|                         BACKEND EN DOCKER (RED oyl-network)                     |
|                                                                                 |
|                      [ API GATEWAY ] (Puerto 8080 en host)                      |
|                                     │                                           |
|            ┌────────────────────────┼────────────────────────┐                  |
|            ▼                        ▼                        ▼                  |
|   [ ms-usuarios:8081 ]    [ ms-productos:8082 ]     [ ms-ventas:8083 ]          |
|      /api/usuarios/**       /api/productos/**         /api/ventas/**            |
|            │                        │                        │                  |
|            └────────────────────────┼────────────────────────┘                  |
|                                     ▼                                           |
|                      [ POSTGRESQL CENTRALIZADO:5432 ]                           |
|                      (Bases de datos independientes)                            |
|                       ├── oyl_usuarios                                          |
|                       ├── oyl_productos                                         |
|                       └── oyl_ventas                                            |
|                                                                                 |
|   [ EUREKA SERVER:8761 ] ── Service Registry (Todos registrados como UP)        |
+---------------------------------------------------------------------------------+
```

> **¿Por qué se usa `192.168.1.14:8080` en lugar de `10.0.2.2:8080`?**
>
> - `10.0.2.2` **sólo** existe dentro del emulador estándar de Android Studio como puente hacia el localhost.
> - Si pruebas en un **teléfono físico real** (conectado por Wi-Fi), el teléfono no conoce `10.0.2.2` y da error de conexión.
> - Usando la IP local de tu PC en la red WiFi (`192.168.1.14:8080`), la app funciona **tanto en el teléfono físico como en el emulador**.

---

## 2. Solución y Conexión a la Base de Datos PostgreSQL

### ¿Por qué fallaba la creación de las bases de datos?

1. **Volumen persistente anterior**: Docker almacena los datos de Postgres en un volumen (`postgres_data`). Si se levantó por primera vez antes de tener el script de inicialización o con un script incompleto, Postgres **no vuelve a ejecutar** los scripts de `/docker-entrypoint-initdb.d/` porque detecta que la carpeta de datos ya existe.
2. **Postgres de Windows vs Postgres de Docker**: Tu Windows tenía instalado un Postgres con clave `admin`, pero el PostgreSQL de Docker usa las credenciales del `docker-compose.yml` (`postgres` / `postgres`).

### Credenciales oficiales para conectar DBeaver o pgAdmin

Para ver las bases de datos en DBeaver, asegúrate de que Docker esté prendido y usa estos parámetros:

| Parámetro         | Valor                                                    |
| ------------------ | -------------------------------------------------------- |
| **Host**     | `localhost`                                            |
| **Port**     | `5432`                                                 |
| **Database** | `oyl_usuarios` (o `oyl_productos`, o `oyl_ventas`) |
| **Username** | `postgres`                                             |
| **Password** | `postgres` *(¡ojo: es `postgres`, no `admin`!)* |

#### Consultas SQL para verificar datos:

```sql
-- En base de datos oyl_usuarios:
SELECT id, nombre, apellido, email, rol, activo FROM usuarios;

-- En base de datos oyl_productos:
SELECT id, nombre, precio, stock, categoria_id FROM productos;
SELECT * FROM categorias;

-- En base de datos oyl_ventas:
SELECT * FROM ventas;
SELECT * FROM detalle_ventas;
```

---

## 3. Formas de Ver la Interacción Frontend ↔ Backend en Tiempo Real

### Forma 1: Logcat en Android Studio (Trazabilidad y Tráfico HTTP)

En la app Android, se configuraron logs claros con emojis y tags específicos para que puedas filtrar las acciones clave:

1. Abre **Android Studio** y la pestaña **Logcat**.
2. **Filtro general para ver toda la actividad de OYL Frutos Secos**:
   ```text
   tag:OYL | tag:OkHttp
   ```
3. **Filtros por acción específica**:| Acción                                | Filtro en Logcat                                         | Ejemplo de mensaje que verás                                                                                                                |
   | -------------------------------------- | -------------------------------------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------- |
   | **Inicio de Sesión (con Rol)**  | `tag:LoginViewModel` o `tag:UsuarioRepository`       | `[OYL-AUTH] Iniciando sesión como: ADMIN \| Usuario/Email: 'admin@oyl.cl'[OYL-AUTH] Sesión iniciada con éxito como: ADMIN` o `CLIENTE` |
   | **Crear / Modificar Producto**   | `tag:GestionProductos`                                 | `[OYL-PRODUCTO] NUEVO PRODUCTO CREADO: 'Mix Almendras' \| Precio: $5990` o `[OYL-PRODUCTO] PRODUCTO MODIFICADO`                           |
   | **Cambio a "En preparación"**   | `tag:PedidosViewModel`                                 | `[OYL-PEDIDO] PEDIDO #3 PASO A 'EN PREPARACION'. Taller preparando frutos secos.`                                                          |
   | **Edición de Cliente / Perfil** | `tag:PerfilViewModel` o `tag:UsuarioRepository`      | `[OYL-CLIENTE] PERFIL DE CLIENTE ACTUALIZADO: Nombre: 'Carlos' \| Email: '...'`                                                             |
   | **Realización de una Compra**   | `tag:PedidoRepository` o `tag:ConfirmacionViewModel` | `[OYL-COMPRA] NUEVA COMPRA REALIZADA: Pedido #5 \| Total: $12.980`                                                                          |
   | **Peticiones HTTP al Backend**   | `tag:OkHttp`                                           | `--> POST http://192.168.1.14:8080/api/ventas` y `<-- 200 OK`                                                                            |

---

### Forma 2: Logs de Docker en la Terminal (Procesamiento del Backend)

Puedes ver cómo cada microservicio recibe la petición que envió la app:

Abre una terminal PowerShell y corre:

#### Ver el tráfico pasando por el Gateway:

```powershell
docker logs -f oyl-api-gateway
```

#### Ver el microservicio de Usuarios (Login/Registro):

```powershell
docker logs -f oyl-ms-usuarios
```

#### Ver el microservicio de Productos (Catálogo):

```powershell
docker logs -f oyl-ms-productos
```

#### Ver el microservicio de Ventas (Pedidos):

```powershell
docker logs -f oyl-ms-ventas
```

---

### Forma 3: Eureka Server Dashboard (Estado de los Servicios)

1. Abre tu navegador web en:**[http://localhost:8761](http://localhost:8761)**
2. En la sección **Instances currently registered with Eureka**, verás los 4 servicios registrados en verde (`UP`):
   - `API-GATEWAY`
   - `MS-USUARIOS`
   - `MS-PRODUCTOS`
   - `MS-VENTAS`

---

## 4. Guía de Prueba Paso a Paso (Demostración para Evaluación)

Sigue este flujo para demostrar toda la integración:

### Paso 1: Encender los Contenedores

En la raíz del proyecto:

```powershell
docker compose up -d
```

Verifica que los 6 contenedores estén arriba:

```powershell
docker ps
```

### Paso 2: Probar el Catálogo en la App

1. Abre la app en el emulador.
2. Inicia sesión como cliente o ve al catálogo.
3. **Observa**: El catálogo muestra los 12 productos reales cargados desde PostgreSQL vía `ms-productos:8082` a través del Gateway `8080`.
4. En Logcat verás:
   ```text
   --> GET http://10.0.2.2:8080/api/productos
   <-- 200 OK (12 items)
   ```

### Paso 3: Probar el Login con el Backend

1. En la pantalla de login, ingresa:
   - **Usuario / Email**: `admin@oyl.cl`
   - **Contraseña**: `admin123`
   - **Rol**: Administrador
2. Presiona "Iniciar Sesión".
3. En Logcat verás la llamada a `POST /api/usuarios/login` y la respuesta exitosa.

### Paso 4: Realizar una Compra y Verificar en PostgreSQL

1. Agrega productos al carrito (ej. 2x Almendras).
2. Ve al carrito y presiona "Continuar al Pago".
3. Confirma el pedido.
4. **Verificación en DBeaver / Terminal**:
   Corre este comando para ver la venta recién guardada en PostgreSQL:
   ```powershell
   docker exec -i oyl-postgres psql -U postgres -d oyl_ventas -c "SELECT * FROM ventas;"
   docker exec -i oyl-postgres psql -U postgres -d oyl_ventas -c "SELECT * FROM detalle_ventas;"
   ```
5. En la app, ve a "Mis Pedidos" y verás el pedido listado con los datos sincronizados del backend.

### Paso 5: Demostración de Resiliencia / Modo Offline (Room Fallback)

1. Apaga el contenedor del gateway o de los microservicios:
   ```powershell
   docker stop oyl-api-gateway
   ```
2. Usa la app en el emulador:
   - Podrás iniciar sesión y ver los productos gracias al caché local de **SQLite Room**.
3. Vuelve a encenderlo:
   ```powershell
   docker start oyl-api-gateway
   ```
   - La app vuelve a comunicarse fluidamente con el backend.

---

## 5. Ejecutar Pruebas Unitarias y Coverage (JaCoCo)

### A. Pruebas Unitarias de la App Android (`app/src/test/`)

Las pruebas unitarias siguen el enfoque **Preparar / Actuar / Verificar** con **Kotest (`shouldBe`) + MockK (`mockk`, `every`, `coEvery`, `verify`, `coVerify`) + `kotlinx-coroutines-test` (`runTest`, `StandardTestDispatcher`)**:

- **Repositorios (`app/src/test/java/com/oyl/frutossecos/repository/`)**:
  - `ProductoRepositoryTest.kt`
  - `CarritoRepositoryTest.kt`
  - `UsuarioRepositoryTest.kt`
  - `NotificacionRepositoryTest.kt`
  - `PedidoRepositoryTest.kt`
- **ViewModels (`app/src/test/java/com/oyl/frutossecos/viewmodel/`)**:
  - `LoginViewModelTest.kt`, `RegistroViewModelTest.kt`, `PerfilViewModelTest.kt`
  - `CatalogoViewModelTest.kt`, `DetalleViewModelTest.kt`, `CarritoViewModelTest.kt`, `ConfirmacionViewModelTest.kt`
  - `PedidosViewModelTest.kt`, `NotificacionesViewModelTest.kt`, `MapaViewModelTest.kt`, `DashboardViewModelTest.kt`
  - `GestionProductosViewModelTest.kt`, `GestionInventarioViewModelTest.kt`, `EscanerQrViewModelTest.kt`

> **Inyección de dependencias para pruebas (`@JvmOverloads`)**: Todos los ViewModels bajo prueba permiten inyectar repositorios/DAOs simulados por constructor manteniendo valores por defecto con `AppDatabase.getDatabase(application)` en producción (`MapaViewModel`, `GestionProductosViewModel`, `GestionInventarioViewModel`, `EscanerQrViewModel`, `PedidosViewModel`, `ConfirmacionViewModel`, etc.).

#### Cómo verlas y ejecutarlas individualmente en Android Studio

1. En el panel izquierdo (**Project**), en la vista **Android**, despliega `app > kotlin+java` y abre el paquete **`com.OYL.frutossecos (test)`** (en disco corresponde a `app/src/test/java/com/oyl/frutossecos/`).
2. Abre cualquier archivo de test (por ejemplo `ProductoRepositoryTest.kt` o `CatalogoViewModelTest.kt`). En el margen izquierdo del editor verás un **triángulo verde (`▶`)**:
   - El triángulo verde junto a `class ...` ejecuta **todas las pruebas de ese archivo**.
   - El triángulo verde junto a cada `@Test fun ...` ejecuta **solo esa prueba individual**.
3. Si haces clic en el triángulo verde y eliges **Run '...' with Coverage**, Android Studio muestra en el panel **Coverage** los porcentajes y marca en el editor las líneas cubiertas (verde) y no cubiertas (rojo).
4. En la pestaña inferior **Run** verás el árbol con cada prueba ejecutada (`✓` en verde si pasa o `✗` en rojo si falla), y podrás re-ejecutar pruebas individuales desde allí.

#### Cómo ejecutarlas por terminal

1. **Ejecutar todas las pruebas unitarias** (en la raíz del proyecto):
   ```powershell
   .\gradlew.bat testDebugUnitTest
   ```
2. **Ejecutar una clase o prueba específica**:
   ```powershell
   .\gradlew.bat testDebugUnitTest --tests "com.OYL.frutossecos.repository.ProductoRepositoryTest"
   .\gradlew.bat testDebugUnitTest --tests "com.OYL.frutossecos.viewmodel.CatalogoViewModelTest.alCrearse_cargaLosProductos"
   ```
3. **Ver reporte visual de resultados (HTML)**:
   ```powershell
   start app\build\reports\tests\testDebugUnitTest\index.html
   ```

### B. Reporte de Coverage de la App Android (JaCoCo)

1. **Generar el reporte limpio para presentación** (incluye los 5 repositorios y los 14 ViewModels/UiStates de las pantallas del proyecto):
   ```powershell
   .\gradlew.bat coveragePresentacion
   ```
   *(Si deseas el reporte completo de todos los paquetes del proyecto, puedes usar `.\gradlew.bat createDebugUnitTestCoverageReport`.)*
2. **Abrir el reporte de coverage en el navegador**:
   ```powershell
   start app\build\reports\coverage\test\debug\index.html
   ```
3. **Resultados alcanzados (`182` pruebas unitarias pasando, `0` fallos — `91%` cobertura total de instrucciones)**:
   - `gestionproductos`: 98% | `data.repository`: 96% | `login`: 95% | `gestioninventario`: 94% | `perfil`: 93%
   - `pedidos`: 92% | `dashboard`: 91% | `notificaciones`: 90% | `carrito`: 87% | `escanerqr`: 87%
   - `catalogo`: 86% | `mapa`: 83% | `detalle`: 82% | `confirmacion`: 80% | `registro`: 80%

> **Tip desde Android Studio**: también puedes hacer clic derecho sobre la carpeta `com.OYL.frutossecos (test)` y seleccionar **Run 'Tests in ...'** o **Run 'Tests in ...' with Coverage**.

### C. Pruebas Unitarias del Backend (Opcional)

```powershell
mvn -f backend\pom.xml test
```
