# TI Solutions — Sistema web de gestión de servicios

Sistema web para centralizar la **atención de clientes, cotizaciones, programación de servicios técnicos e informes**
de TI Solutions (telecomunicaciones y seguridad electrónica).

**Frontend:** Angular 22 (carpeta `frontend/`) · **Backend:** API REST con Spring Boot 3.3 y Java 17 ·
**Base de datos:** SQL Server. Montos en **soles (S/)**, precios con **IGV incluido**.

## Módulos implementados

| Módulo | Qué incluye |
|---|---|
| **4.1 Atención y clientes** | Registro de clientes (persona natural con DNI o empresa con RUC validado), solicitudes de servicio desde la web, portal "Mi cuenta" con el seguimiento de cada trabajo |
| **4.2 Proveedores y cotizaciones** | Catálogo de productos por proveedor con historial de precios y disponibilidad referencial; cotización maestro-detalle con cálculo automático de margen e IGV, estados, versiones, conversación con el cliente; órdenes de compra al proveedor con la serie de cada equipo recibido |
| **4.3 Servicios técnicos** | Visitas técnicas e instalaciones, asignación de técnicos sin cruces de horario y dentro del horario de atención, informe técnico desde el celular con materiales y fotos, acta de retiro de equipo y garantía por número de serie |
| **4.4 Administración** | Usuarios del personal (Administrador, Ventas, Técnico), bloqueo, claves temporales, bitácora de accesos |
| **4.5 Reportes** | Dashboard con indicadores y gráfico de cotizaciones por estado; avisos al personal (solicitudes nuevas y respuestas de clientes) |

## Requisitos

| Herramienta | Versión | Notas |
|---|---|---|
| JDK | 17 | Por ejemplo Eclipse Temurin 17 |
| Maven | 3.9+ | Debe estar en el `PATH` (`mvn -v`) |
| SQL Server | 2019 o superior | **TCP/IP activo en el puerto 1433** y **autenticación mixta** |
| SSMS | cualquiera | Para ejecutar los scripts y crear el usuario |
| Node.js | 22 o superior | Para el frontend Angular |

## Cómo ejecutarlo

### 1. Crear la base de datos
En SQL Server Management Studio (con *Windows Authentication*) abra y ejecute, **en este orden**, los scripts de `database/`:

| Script | Qué hace |
|---|---|
| `01_schema.sql` | Crea la base `tisolutions`, tablas y restricciones (CHECK, FK, UNIQUE) |
| `02_datos_prueba.sql` | Roles y datos iniciales |
| `03_login.sql` | Cuentas de clientes, seguridad del personal y bitácora de accesos |
| `04_tecnicos_catalogo.sql` | Servicios técnicos, informes con fotos y catálogo de productos |
| `05_portal_cliente.sql` | Conversación cliente-Ventas, actas de retiro de equipo, órdenes de compra con series y avisos al personal |
| `06_datos_demo.sql` | **Datos de demostración** (7 clientes con solicitudes, cotizaciones en todos los estados, visitas, instalaciones, compras y una garantía). Viene en el ZIP de entrega |

> Si ejecuta `06_datos_demo.sql`, reemplaza los datos de ejemplo de 02 y 04 por los de la demo.
> **No vuelva a ejecutar `01` ni `04` sobre una base con datos**: recrean tablas y se pierde la información.

### 2. Crear el usuario de la aplicación
La app se conecta con un usuario de SQL Server. En SSMS abra **New Query**, cambie la contraseña y ejecute:

```sql
CREATE LOGIN app_tisolutions WITH PASSWORD = 'CambieEstaClave123!', CHECK_POLICY = ON, CHECK_EXPIRATION = OFF;
GO
USE tisolutions;
GO
CREATE USER app_tisolutions FOR LOGIN app_tisolutions;
ALTER ROLE db_datareader ADD MEMBER app_tisolutions;
ALTER ROLE db_datawriter ADD MEMBER app_tisolutions;
GO
```

### 3. Indicar el usuario y la contraseña a la app
Con variables de entorno (la contraseña **nunca** se escribe en el código). En PowerShell, una sola vez:

```
setx DB_USER "app_tisolutions"
setx DB_PASSWORD "CambieEstaClave123!"
```

Cierre y vuelva a abrir la terminal o el IDE para que las tome.

### 4. Fotos de los informes de la demo
Copie el contenido de `database/fotos-demo/` (incluida en el ZIP de entrega) a la carpeta
`C:\Users\<su usuario>\tisolutions-archivos\` (créela si no existe). Ahí guarda el sistema las fotos de los informes
técnicos. Se puede cambiar con la variable de entorno `ARCHIVOS_RUTA`.

### 5. Ejecutar (dos terminales)

**Terminal 1, backend** (dentro de la carpeta `tisolutions`, donde está `pom.xml`):
```
mvn spring-boot:run
```
Espere el mensaje `Started TiSolutionsApplication`.

**Terminal 2, frontend** (dentro de `tisolutions/frontend`). La primera vez instale las dependencias:
```
npm.cmd install
npm.cmd start
```
(En PowerShell use `npm.cmd`; si usa CMD o Git Bash basta con `npm`.)

Abra **http://localhost:4200**.

| Quién | Dirección |
|---|---|
| Clientes (persona natural o empresa) | http://localhost:4200/login (y **Registrarse**) |
| Personal (Administrador, Ventas, Técnico) | http://localhost:4200/intranet/login |

### 6. Versión final (un solo servidor)
```
cd frontend
npm.cmd run build
cd ..
mvn package
java -jar target/tisolutions-cotizaciones-1.0.0.jar
```
Maven copia el Angular compilado dentro del `.jar` y todo queda en **http://localhost:8080**.

### Pruebas automáticas
```
mvn test
```
24 pruebas unitarias (JUnit 5): estados de la cotización y del acta, cálculos, contraseñas, DNI/RUC, horario de atención y respuesta del cliente.

## Cuentas de prueba (con `06_datos_demo.sql`)

**Personal** — entran por `/intranet/login`:

| Rol | Correo | Contraseña |
|---|---|---|
| Administrador | admin.demo@tisolutions.pe | AdminDemo2026 |
| Ventas | maria.lopez@tisolutions.pe | Maria2026Ven |
| Ventas | rosa.martinez@tisolutions.pe | Ventas2026Demo |
| Ventas (clave temporal: pide cambiarla) | diego.paredes@tisolutions.pe | Temporal2026A |
| Técnico | luis.vera@tisolutions.pe | Luis2026Tec |
| Técnico | pedro.gomez@tisolutions.pe | Pedro2026Tec |
| Técnico | carlos.medina@tisolutions.pe | Prueba2026Tec |
| Técnico | jorge.salazar@tisolutions.pe | Jorge2026Tec |
| Técnico | tomas.rojas@tisolutions.pe | Tomas2026Tec |

**Clientes** — entran por `/login`. Todos con la contraseña **Cliente2026**:

| Cliente | Correo | Estado de su trabajo |
|---|---|---|
| Inversiones Andinas del Sur (empresa) | carla.mendoza@andinasdelsur.test | Solicitud nueva, sin atender |
| Lucía Fernández Castro | lucia.fernandez@correo.test | Visita técnica programada |
| Clínica Dental Sonrisa Perú (empresa) | ricardo.salas@sonrisaperu.test | Cotización en negociación (pidió un cambio) |
| Andrés Quispe Mamani | andres.quispe@correo.test | Cotización v2 esperando respuesta |
| Valeria Gutiérrez Ramos | valeria.gutierrez@correo.test | Cotización rechazada con motivo |
| Ferretería El Constructor (empresa) | miguel.torres@elconstructor.test | Cotización aceptada, equipos recibidos e instalación programada |
| Rosa Elena Vargas Linares | rosa.vargas@correo.test | Trabajo terminado con informe y fotos; garantía de una cámara atendida y cerrada sin cobrar |

Todos estos datos se crearon usando el propio sistema (registro de clientes, solicitudes, cotizaciones, órdenes e informes).

Para registrar un cliente nuevo: RUC válido de prueba `20131312955`; DNI de 8 dígitos no usado; celular de 9 dígitos que empiece con 9.

## Flujo del sistema

Pensado para una empresa pequeña (pocas solicitudes al día): el cliente hace lo mínimo y cada paso del personal es un solo botón.

1. El cliente se registra y envía una **solicitud**. Ventas recibe un aviso.
2. Ventas crea el borrador de la cotización. Si hay que medir el lugar, pulsa **Requiere visita técnica**: se crea la orden de visita y se abre para asignar técnico y fecha (la fecha se acuerda con el cliente por teléfono; el cliente la ve en su cuenta).
3. El técnico, desde el celular, sube fotos, registra medidas y materiales estimados y pulsa **Finalizar orden**. La cotización vuelve a Borrador.
4. Ventas completa la cotización y pulsa **Guardar y enviar al cliente** (los precios quedan fijos).
5. El cliente la **acepta** con un clic, la **rechaza** con motivo o **comenta** (pasa a En negociación). Si hay que cambiar algo, Ventas pulsa **Corregir y reenviar** (se crea la versión 2, que reemplaza a la anterior al enviarse).
6. Al aceptar se generan la **orden de instalación** (con la dirección de la visita) y una **orden de compra por proveedor**. Cuando se recogen los equipos, Ventas pulsa **Registrar recepción** e ingresa la serie de cada equipo.
7. Ventas programa la instalación; el técnico registra su **informe con fotos** y la finaliza. El cliente ve "Trabajo terminado" con todo el historial.
8. **Garantía**: si un equipo falla, el cliente envía una solicitud de soporte; en la visita el técnico registra el **acta de retiro** y el sistema indica si aplica garantía según la serie. Cuando el equipo vuelve (cambiado o reparado), Ventas pulsa **Registrar devolución** y cierra la cotización con **Cerrar sin cobrar**.

## Reglas principales

- **Una transacción por operación**: la cabecera y todas sus líneas se guardan juntas o no se guarda nada.
- **Estados de la cotización**: Borrador → (Requiere visita) → Emitida → En negociación → Aceptada / Rechazada / Sin respuesta; Anulada y Reemplazada. Solo se permiten las transiciones definidas en `EstadoCotizacion`; rechazar, sin respuesta, anular, cerrar sin cobrar y requerir visita exigen motivo.
- **Solo Borrador y Requiere visita son editables.** El borrador puede guardarse sin líneas, pero para enviarlo necesita al menos una y un total mayor a cero. Al enviar, los precios quedan congelados; para cambiarlos se usa **Corregir y reenviar** (C-00001 v2) y la anterior pasa a *Reemplazada*.
- **No se cierra una cotización con equipos del cliente sin devolver.**
- **El cliente nunca ve borradores**, ni costos de proveedor ni márgenes.
- **Precio original conservado**: cada línea copia el costo del proveedor; si el proveedor lo cambia, la cotización no cambia.
- **Concurrencia**: si dos usuarios editan la misma cotización, el segundo recibe un aviso (`fila_version`).
- **Técnicos**: no se asignan dos servicios a la misma hora; solo se programa dentro del horario de atención con 2 horas de anticipación; reprogramar exige motivo.
- **Informe técnico**: no se puede finalizar sin actividades, datos del lugar (en visitas) y al menos una foto; las fotos se validan por su contenido (JPG, PNG o WEBP, máximo 5 MB).
- **Compras y garantía**: los equipos con serie exigen una serie por unidad al recibirlos; la garantía (12 meses, `app.garantia.meses`) aplica si la serie fue vendida e instalada por la empresa.
- **Catálogo**: un proveedor no puede tener dos productos con el mismo nombre ni dos proveedores el mismo nombre.

## Cálculos (precios con IGV incluido)

| Dato | Fórmula |
|---|---|
| Precio unitario (producto/material) | `ROUND(costo × (100 + margen) / 100, 2)` |
| Precio unitario (mano de obra) | lo ingresa el usuario |
| Importe de línea | `ROUND(cantidad × precio, 2)` |
| Total | `Σ importes` |
| Valor de venta (subtotal) | `ROUND(total / (1 + tasa IGV), 2)` |
| IGV | `total − subtotal` |

El navegador muestra una vista previa; **el servidor recalcula siempre** al guardar (`CalculadoraCotizacion`).

## Configuración (`src/main/resources/application.properties`)

| Propiedad | Valor | Uso |
|---|---|---|
| `app.igv.tasa` | 0.18 | IGV (se congela en cada cotización) |
| `app.margen.defecto` | 30 | Margen sugerido (%) |
| `app.seguridad.max-intentos` / `minutos-bloqueo` | 5 / 15 | Bloqueo por intentos fallidos |
| `app.horario.lunes-viernes` / `sabado` / `domingo` | 08:00-18:00 / 08:00-13:00 / (cerrado) | Horario de atención |
| `app.horario.anticipacion-minutos` | 120 | Anticipación mínima para programar |
| `app.garantia.meses` | 12 | Meses de garantía de los equipos vendidos |
| `app.archivos.ruta` | `~/tisolutions-archivos` | Carpeta de fotos (variable `ARCHIVOS_RUTA`) |
| `server.servlet.session.timeout` | 30m | Duración de la sesión sin uso |

Variables de entorno: `DB_USER`, `DB_PASSWORD` (obligatorias), `ADMIN_EMAIL` / `ADMIN_PASSWORD` (opcional: crea un
administrador al arrancar si no existe), `ARCHIVOS_RUTA`, `SESSION_COOKIE_SECURE` (true en producción con HTTPS).

## Seguridad

- **Dos accesos separados**: clientes (`cuenta_cliente`, `/api/portal`) y personal (`usuario`, `/api/intranet`), cada uno con su propia sesión.
- **Roles por ruta**: Administrador, Ventas, Técnico y Cliente; el backend revisa sesión y rol en cada petición.
- Contraseñas con **BCrypt**; **bloqueo de 15 minutos** tras 5 intentos fallidos; el mensaje no revela si el correo existe.
- Sesión en el servidor con cookie **HttpOnly**; protección **CSRF** (`XSRF-TOKEN` / `X-XSRF-TOKEN`).
- Clave temporal obligatoria de cambiar para el personal nuevo; **bitácora** de todos los accesos.
- Contraseñas de la base y del primer administrador solo por variables de entorno.

## Estructura

```
database/                     Scripts SQL (estructura con CHECK/FK, datos iniciales)
src/main/java/pe/tisolutions/          BACKEND (API REST)
  dominio/                    Entidades JPA y enums de estados
  repositorio/                Spring Data JPA (consultas)
  servicio/                   Reglas de negocio (cotizaciones, servicios, horario, portal, catálogo, compras, actas, avisos...)
  seguridad/                  Spring Security: dos accesos, roles, bloqueo, CSRF, primer administrador
  dto/                        Objetos JSON que entran y salen de la API
  excepcion/                  Excepciones y ManejadorErroresApi (formato único de errores)
  web/api/                    Controladores REST
src/test/java/                Pruebas unitarias (JUnit 5)
frontend/src/app/                      FRONTEND (Angular)
  core/                       Sesión, guardias, interceptor de errores, formatos, cálculo y modelos
  acceso/                     Login de clientes, registro, login de la intranet
  portal/                     Mi cuenta y seguimiento del cliente
  cotizaciones/               Lista, formulario maestro-detalle y detalle
  intranet/                   Dashboard, usuarios, técnicos, catálogo, servicios, avisos y panel del técnico
  compras/                    Órdenes de compra y recepción con series
  actas/                      Actas de retiro de equipo
```

## API

**Portal de clientes** (`/api/portal`, sesión de cliente):

| Método | Ruta | Uso |
|---|---|---|
| POST | `/auth/login` · `/auth/logout` · `/auth/registro` | Iniciar / cerrar sesión, crear cuenta |
| GET | `/auth/yo` | Sesión actual |
| GET | `/mi-cuenta` | Datos, solicitudes y cotizaciones del cliente |
| POST | `/solicitudes` | Nueva solicitud |
| GET | `/solicitudes/{id}` · `/cotizaciones/{id}` | Seguimiento del trabajo |
| POST | `/cotizaciones/{id}/respuesta` | Aceptar, rechazar o comentar |
| GET | `/servicios/{id}/fotos/{fotoId}` | Foto del informe |
| GET | `/actas/{actaId}` | Acta de retiro de un equipo (para imprimir) |

**Intranet** (`/api/intranet`, sesión del personal):

| Método | Ruta | Uso |
|---|---|---|
| POST | `/auth/login` · `/auth/logout` · `/auth/cambiar-password` | Acceso del personal |
| GET | `/admin/resumen` | Dashboard (Administrador) |
| GET · POST · PUT | `/admin/usuarios` y `/admin/usuarios/{id}` (`/estado`, `/restablecer`) | Gestión del personal |
| GET · POST | `/cotizaciones` | Listar con filtros / registrar |
| GET · PUT · DELETE | `/cotizaciones/{id}` | Consultar / editar / eliminar borrador |
| GET | `/cotizaciones/config` | Margen, IGV, estados y clientes |
| POST | `/cotizaciones/{id}/estado` · `/nueva-version` | Cambiar estado (enviar, aceptar, cerrar sin cobrar...) / corregir y reenviar |
| GET | `/cotizaciones/{id}/cadena` | Documentos relacionados (solicitud, órdenes, compras, actas) |
| GET · POST | `/cotizaciones/{id}/comentarios` | Conversación con el cliente |
| GET | `/catalogo/productos?q=` · `/catalogo/clientes/{id}/solicitudes` | Búsqueda para el formulario |
| GET · POST · PUT | `/productos`, `/proveedores` (y `/activo`, `/historial`) | Gestión del catálogo |
| GET | `/servicios` · `/servicios/{id}` · `/servicios/horario` · `/servicios/disponibilidad` | Servicios técnicos |
| PUT · POST | `/servicios/{id}/programacion` · `/servicios/{id}/anular` | Programar / anular |
| GET · POST | `/servicios/actas/{actaId}` · `/servicios/actas/{actaId}/devolucion` | Ver acta / registrar devolución |
| GET · POST | `/compras` · `/compras/{id}` · `/compras/{id}/recibida` | Órdenes de compra / registrar recepción con series |
| GET · POST | `/notificaciones` (`/conteo`, `/{id}/leida`, `/leer-todas`) | Avisos del personal |
| GET · POST · PUT | `/tecnicos` | Técnicos (crear y editar: Administrador) |
| GET · POST · PUT · DELETE | `/tecnico/ordenes/...` | Órdenes del técnico: informe, fotos, actas de retiro y finalizar |

Errores: 401 sin sesión, 403 sin permiso, 404 no existe, 409 regla de negocio o concurrencia, 422 validación
(con el campo exacto), 500 inesperado (sin detalles internos).

## Problemas comunes

| Error | Causa |
|---|---|
| `No plugin found for prefix 'spring-boot'` | `mvn` se ejecutó fuera de la carpeta `tisolutions` (donde está `pom.xml`) |
| `TCP/IP connection to the host localhost, port 1433 has failed` | SQL Server apagado o TCP/IP desactivado (*SQL Server Configuration Manager → Protocols → TCP/IP*) |
| `Login failed for user` | Contraseña incorrecta, usuario sin acceso a `tisolutions` o autenticación mixta desactivada |
| `npm.ps1 no se puede cargar` | Use `npm.cmd` en PowerShell |
| `Port 8080 was already in use` | Ya hay otro backend abierto |

## Mejoras futuras

- Generación de PDF y envío automático por correo o WhatsApp.
- Conformidad digital del cliente al terminar el servicio.
- Recuperación de contraseña por correo.
