# GymStock

Tienda de suplementos deportivos. HTML, CSS y JavaScript sin frameworks en el frontend; Java, Spring Boot y MySQL en el backend. Incluye catálogo, ofertas, ranking, carrito, pedidos, cuatro CRUD administrativos, inventario e informes.

## Iniciar en el equipo original

1. Detén la versión anterior de GymStock si está ejecutándose (no elimines MySQL ni sus datos).
2. Descomprime este proyecto en una carpeta nueva.
3. Haz doble clic en `Iniciar.bat`.

- Tienda: http://127.0.0.1:8080/
- Administración: http://127.0.0.1:8080/#admin
- Usuario local: `admin`; contraseña local: `123`.

Se requiere Java 25 en PATH y la instalación MySQL existente en `%LOCALAPPDATA%\GymStock` (`mysql`, `gymdb`, `gym-dev.xml`). El ZIP no contiene credenciales de MySQL ni la base instalada. No borres esa ubicación. Los registros de inicio se guardan allí. Si falla, revisa `aplicacion.log` y `errores.log`.

## Estructura

- `frontend/`: `index.html` (tienda), `panel.html` (administración), `style.css` (estilos), `api.js` (HTTP y utilidades), `tienda.js` (catálogo y compra), `panel.js` (gestión), logotipo y fotografías.
- `backend/java/co/gymstock/`: Java. `App` inicia Spring Boot; `Base` ejecuta SQL; `AdminRepository` administra credenciales; `CatalogoController` expone catálogo y CRUD; `ConsultasController` expone pedidos e informes; `Operaciones` gestiona pedidos y existencias; `CatalogoLocal` inicializa datos sintéticos; `Datos` define entradas y validaciones; `Errores` gestiona respuestas de error; `Seguridad` protege la administración.
- `backend/application*.properties`: conexión y configuración de Spring Boot.
- `database/`: tres migraciones SQL y `catalogo-local.json` con datos de productos.
- `pom.xml`, `.mvn/`, `mvnw`, `mvnw.cmd`: configuración y herramientas estándar de Maven.
- `target/gymstock-1.0.0.jar`: ejecutable generado.
- `Iniciar.bat` e `Iniciar-GymStock.ps1`: inicio automático en Windows.
- `Dockerfile`, `.dockerignore`: construcción para un futuro despliegue; no intervienen en el arranque local.

El navegador utiliza Fetch para enviar solicitudes HTTP a `/api`. Spring Boot procesa la solicitud, ejecuta SQL parametrizado mediante JDBC y responde con JSON. Maven empaqueta `frontend` como recursos estáticos y `database/*.sql` como migraciones Flyway. No hace falta Node.js, npm, Angular, TypeScript ni Tailwind.

## Compilar después de modificar el código

Con GymStock detenido, ejecuta desde la raíz del proyecto en PowerShell:

```powershell
.\mvnw.cmd clean package
```

La primera compilación requiere internet y JDK 25. El ejecutable queda en `target/gymstock-1.0.0.jar`. En Linux, el comando equivalente es `./mvnw clean package`. Luego inicia con `Iniciar.bat` en Windows.

## Otro equipo o despliegue

Instala Java 25 y MySQL 8.4. Crea una base `gymstock` y un usuario con permisos sobre ella, incluidos los necesarios para las migraciones Flyway. No uses root en la aplicación. Configura las variables `DB_URL` (URL JDBC), `DB_USER`, `DB_PASSWORD`, `ADMIN_USER` y `ADMIN_PASSWORD`. Ejecuta `java -jar target/gymstock-1.0.0.jar`. Para un entorno local, activa `SPRING_PROFILES_ACTIVE=local` y `SERVER_ADDRESS=127.0.0.1`; se permiten las credenciales de demostración `admin/123` exclusivamente en ese entorno. Para producción no actives `local`, usa contraseña segura (mínimo 12 caracteres y máximo 72 bytes), HTTPS, `SERVER_SERVLET_SESSION_COOKIE_SECURE=true`, y una base de datos privada con almacenamiento persistente. Railway puede construir con el Dockerfile de la raíz; configura `SERVER_ADDRESS=0.0.0.0` y los secretos de conexión en la plataforma. No se ha validado ese despliegue.

## Datos y entrega académica

El catálogo ampliado contiene 32 presentaciones de 25 productos comerciales. Clientes, pedidos, precios y ventas son sintéticos. El ranking cuenta únicamente unidades de pedidos entregados. Las fotografías se conservaron del proyecto original para uso local no comercial; revisa `frontend/productos/AVISO.txt` y obtén autorización o sustitúyelas antes de publicar. No hay pagos reales.

| Funcionalidad | Implementación |
|---|---|
| Catálogo, búsqueda, filtros y ofertas | Consulta SQL y frontend de tienda |
| Compra sin cuenta | Carrito, validación de stock y registro de pedido |
| CRUD de productos, categorías, clientes y promociones | Panel administrativo y API REST |
| Inventario y pedidos | Movimientos, reservas, cancelaciones y devoluciones |
| Informes | Consultas filtrables, ranking y CSV |

Modelo relacional: categoría → producto; producto → promoción; cliente → pedido; pedido → detalle; producto → detalle y movimiento; pedido → movimiento; administrador independiente. Las claves y restricciones están en `database/V1__modelo.sql`. Las migraciones originales se conservaron sin modificaciones para no invalidar sus sumas de comprobación en una base existente.

Evidencias históricas reportadas por OpenCode en las versiones anteriores: 8/8 JUnit y 4/4 escenarios de integración, comprobaciones HTTP y Chrome, concurrencia, rollback, devolución de existencias, CRUD, CSRF, informes y catálogo. Segunda iteración: 30 clientes, 66 pedidos, 158 movimientos y 9 promociones; no se reportaron diferencias de inventario. No son nuevas comprobaciones de ejecución de esta versión. Se eliminaron los archivos de pruebas automatizadas de la entrega conforme a la solicitud; confirmar con la profesora si exige esos archivos. ClickUp y despliegue público siguen pendientes de confirmación.

Validación de esta reorganización: los diez archivos Java se compilaron con JDK 21 y las dependencias del JAR original; los tres archivos JavaScript superaron la comprobación de sintaxis; se reconstruyó el JAR conservando el cargador y las dependencias de Spring Boot. Se verificó la integridad del JAR, sus capas y la coincidencia de los recursos frontend. La configuración Maven mantiene Java 25. No se ejecutó Maven con JDK 25 ni el flujo completo con MySQL en este entorno.
