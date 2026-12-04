# FPConnect API

API REST desarrollada con **Java y Spring Boot** para conectar la aplicación Android **FPConnect** con una base de datos **PostgreSQL**

FPConnect es un proyecto académico realizado en grupo, su objetivo es facilitar la conexión entre estudiantes de Formación Profesional, empresas y centros educativos para buscar, publicar y gestionar ofertas de formación práctica, solicitudes y su seguimiento

La idea de la aplicación es **100%** propia de los alumnos, posterior a realizar un análisis en la necesidad real de alguna herramienta que ayudara a solventar este problema
> **Estado del proyecto:** prototipo en desarrollo.

## 1. Tecnologías

Tecnología | Utilización
Java | Lenguaje del backend. El proyecto se generó con Java 21 y se ha ejecutado localmente con Java 26
Spring Boot 4.2.0 | Servidor y API REST
Spring Web MVC | Controladores y endpoints HTTP
Spring JDBC (`JdbcTemplate`) | Consultas y modificaciones SQL
PostgreSQL | Persistencia de datos
Maven | Gestión de dependencias y compilación
IntelliJ IDEA | Desarrollo del backend

## 2. Arquitectura

```text
Aplicación Android (Kotlin)
          |
          | Peticiones HTTP + JSON
          v
FPConnect API (Spring Boot, puerto 8081)
          |
          | JDBC / consultas SQL
          v
PostgreSQL para la persistencia de los datos  
```

La aplicación Android **no se conecta directamente a PostgreSQL**. Consulta los endpoints de Spring Boot, que acceden a la base de datos y devuelven las respuestas en formato JSON

## 3. Organización de la API

El proyecto separa los controladores por funcionalidades y pantallas, intentando así separar, en parte, las responsabilidades
Esta API no separa en capas las responsabilidades (DTOs, Controladores, Repositorios, Modelos, etc) debido al corto plazo para la realización de la entrega principal

Los controladores se sitúan en el paquete `com.fpconnect.fpconnectapi`. Se utiliza `JdbcTemplate` con SQL, sin necesidad de crear entidades JPA para las consultas actuales.

> **Nota:** la lista refleja la organización acordada durante el desarrollo. Conviene comprobar qué métodos están presentes en cada archivo antes de dar por finalizada la integración, evitando rutas duplicadas entre controladores.

## 4. Base de datos

### Tablas principales

- `fpconnect.usuario`: cuentas de estudiantes, empresas y centros educativos.
- `fpconnect.estudiante`: perfil, estudios y datos del estudiante.
- `fpconnect.empresa`: información de empresas.
- `fpconnect.centro_educativo`: centros educativos.
- `fpconnect.oferta`: ofertas publicadas por empresas.
- `fpconnect.solicitud`: candidaturas enviadas por estudiantes.
- `fpconnect.historial_solicitud`: registro de cambios de las solicitudes.
- `fpconnect.practica`: prácticas vinculadas a solicitudes aceptadas.
- `fpconnect.habilidad` y `fpconnect.estudiante_habilidad`: habilidades de estudiantes.
- `fpconnect.centro_estudio` y `fpconnect.actividad_seguimiento`: estudios ofrecidos y seguimiento.

### Valores de los enumerados admitidos actualmente

| Campo | Valores |
| --- | --- |
| Estudios | `DAM`, `DAW`, `ASIR`, `SMR`, `ADE`, `TCAE` |
| Estado de una oferta | `ACTIVA`, `CERRADA` |
| Estado de solicitud | `ENVIADA`, `EN_REVISION`, `RESUELTA` |
| Resultado de solicitud | `PENDIENTE`, `ACEPTADA`, `RECHAZADA` |

La base de datos incluye restricciones para evitar duplicar una solicitud del mismo estudiante en la misma oferta. También contiene *triggers* para registrar el historial de las solicitudes y crear una práctica cuando una candidatura queda aceptada.

**Importante:** en algunos prototipos Android se usan los estados de oferta «Pendiente» y «Finalizada». La base de datos solo permite `ACTIVA` y `CERRADA`; hay que acordar la correspondencia definitiva antes de conectar todas las acciones de empresa. «Finalizada» puede mostrarse como representación de `CERRADA`, pero «Pendiente» no existe todavía como estado de oferta en PostgreSQL.

El script de creación de tablas y los datos de prueba deben compartirse por separado si no se añaden al repositorio. **Subir el código a GitHub no sube la base de datos ni sus registros.**

## 5. Instalación y ejecución local

### Requisitos

- JDK compatible con el proyecto (se seleccionó **Java 21** al generarlo).
- Maven o integración Maven de IntelliJ IDEA.
- PostgreSQL en funcionamiento.
- Base de datos creada con el esquema `fpconnect` y sus tablas.

### Configuración

En `src/main/resources/application.properties`:

```properties
spring.application.name=FPConnectAPI
server.port=8081

spring.datasource.url=jdbc:postgresql://localhost:5432/postgres
spring.datasource.username=postgres
spring.datasource.password=${DB_PASSWORD}
```

La contraseña se proporciona mediante la variable de entorno `DB_PASSWORD`; **no debe escribirse directamente en el código ni subirse al repositorio**.

En IntelliJ IDEA:

1. Abrir el proyecto Maven `fpconnectapi`.
2. Configurar el JDK del proyecto.
3. Entrar en **Run → Edit Configurations**.
4. Añadir la variable de entorno `DB_PASSWORD` con la contraseña local de PostgreSQL.
5. Ejecutar `FpconnectapiApplication.java`.

El arranque correcto muestra mensajes similares a:

```text
Tomcat started on port 8081 (http)
Started FpconnectapiApplication
```

El arranque del servidor no confirma por sí solo el acceso a la base de datos: es conveniente probar una consulta real.

### Primera comprobación

Abrir en el navegador:

```text
http://localhost:8081/api/ofertas
```

Si la configuración y los datos son correctos, se devuelve un array JSON con las ofertas activas.

## 6. Endpoints

### 6.1. Estudiantes — comprobados en las pruebas locales

| Método | Ruta | Descripción |
| --- | --- | --- |
| `GET` | `/api/ofertas` | Lista las ofertas activas junto al nombre de la empresa. |
| `GET` | `/api/solicitudes` | Devuelve las solicitudes del estudiante de demostración configurado actualmente en el controlador. |

Ejemplo de respuesta de `/api/ofertas` (valores ilustrativos):

```json
[
  {
    "idOferta": 1,
    "empresa": "Empresa de ejemplo",
    "puesto": "Desarrollo de aplicaciones",
    "descripcion": "Colaboración en proyectos de desarrollo."
  }
]
```

**Situación actual:** el botón «Inscribirse» del prototipo Android solo muestra un cuadro de diálogo de confirmación. **No guarda todavía una solicitud real en PostgreSQL.**

### 6.2. Empresas — preparados para integrar y verificar

Las rutas de empresa reciben `idEmpresa`, que corresponde a `fpconnect.empresa.id_usuario`.

| Método | Ruta | Función / pantalla |
| --- | --- | --- |
| `GET` | `/api/empresas/{idEmpresa}/ofertas` | Mostrar ofertas de la empresa — Inicio. |
| `PATCH` | `/api/empresas/{idEmpresa}/ofertas/{idOferta}/estado` | Activar o cerrar una oferta — Inicio. |
| `DELETE` | `/api/empresas/{idEmpresa}/ofertas/{idOferta}` | Eliminar una oferta sin solicitudes relacionadas — Inicio. |
| `POST` | `/api/empresas/{idEmpresa}/ofertas` | Publicar una nueva oferta — Publicar. |
| `PUT` | `/api/empresas/{idEmpresa}/ofertas/{idOferta}` | Modificar una oferta — Publicar. |
| `GET` | `/api/empresas/{idEmpresa}/candidaturas` | Consultar todas las candidaturas — Candidaturas. |
| `GET` | `/api/empresas/{idEmpresa}/candidaturas?idOferta={idOferta}` | Filtrar candidaturas por oferta — Candidaturas. |
| `PATCH` | `/api/empresas/{idEmpresa}/candidaturas/{idSolicitud}/resultado` | Aceptar o rechazar una candidatura. |

También puede existir una ruta de consulta de candidaturas específica por oferta en `EmpresaInicioController`:

```text
GET /api/empresas/{idEmpresa}/ofertas/{idOferta}/candidaturas
```

Conviene mantener únicamente las rutas que correspondan a operaciones reales y revisar que no haya dos controladores registrando el mismo método HTTP y la misma dirección.

#### Publicar o modificar una oferta

Ejemplo de cuerpo JSON:

```json
{
  "titulo": "Desarrollo de aplicaciones",
  "ciclo": "DAM",
  "ubicacion": "Sevilla",
  "plazas": 2,
  "descripcion": "Prácticas de programación y desarrollo.",
  "requisitos": "Conocimientos de Java"
}
```

PostgreSQL exige además un campo `area`. En la versión prevista del controlador de publicación se asigna automáticamente `Formación práctica` cuando se crea una oferta, porque el formulario Android todavía no dispone de ese campo.

#### Cambiar el estado de una oferta

```json
{
  "estado": "CERRADA"
}
```

Solo se admiten los valores existentes en PostgreSQL (`ACTIVA` y `CERRADA`).

#### Aceptar o rechazar una candidatura

```json
{
  "resultado": "ACEPTADA"
}
```

O bien:

```json
{
  "resultado": "RECHAZADA"
}
```

El controlador previsto comprueba el estado de la candidatura, que la oferta pertenezca a la empresa y las plazas disponibles antes de aceptar. La base de datos se encarga de sus restricciones y de los triggers de historial/prácticas.

> **Precaución:** no probar todavía `POST`, `PUT`, `PATCH` o `DELETE` con registros que se quieran conservar. Utilizar datos de prueba o una copia de la base de datos.

## 7. Conexión con Android

La aplicación Android está desarrollada con **Kotlin** y consume la API mediante peticiones HTTP, `HttpURLConnection` y respuestas JSON.

En el emulador Android, `localhost` normalmente hace referencia al propio emulador, no al ordenador. Hay dos opciones para acceder al servidor local:

**Acceso habitual desde el emulador:**

```text
http://10.0.2.2:8081/api/ofertas
```

**Acceso utilizado durante las pruebas con redirección ADB:**

```powershell
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" reverse tcp:8081 tcp:8081
```

Tras ejecutar ese comando, Android puede acceder a:

```text
http://127.0.0.1:8081/api/ofertas
```

La redirección ADB es **temporal** y puede perderse al reiniciar el emulador o el equipo. Spring Boot también debe estar ejecutándose para responder a las peticiones.

Durante el desarrollo local por HTTP, el proyecto Android necesita el permiso `INTERNET` y la configuración correspondiente para permitir tráfico sin cifrar. Para un despliegue real se utilizará HTTPS.

## 8. Estado funcional del proyecto

| Parte | Situación conocida |
| --- | --- |
| API de ofertas del estudiante | Probada desde navegador y emulador. |
| Inicio del estudiante | Muestra ofertas reales de PostgreSQL en las tarjetas. |
| Solicitudes del estudiante | Consulta solicitudes reales y presenta su estado y resultado. |
| Botón «Inscribirse» | Demostración visual mediante `AlertDialog`; no persiste todavía. |
| Perfil del estudiante | Pendiente de conexión a PostgreSQL. |
| Pantallas de empresa | Código de interfaz preparado por el equipo; integración HTTP pendiente. |
| Controladores de empresa | Diseñados a partir de las tres pantallas; requieren revisión y pruebas de ejecución. |
| Inicio de sesión y permisos | Pendientes de implementar en el backend. |

## 9. Seguridad y aspectos pendientes

Este proyecto es un **prototipo académico local**, todavía no una API preparada para publicarse en Internet.

Antes de su despliegue será necesario:

1. Implementar autenticación y autorización: cada estudiante debe ver sus propias solicitudes y cada empresa debe gestionar únicamente sus ofertas y candidaturas.
2. Sustituir el usuario de demostración y los identificadores de empresa pasados en la URL por una identidad validada en el servidor.
3. Validar entradas y respuestas de error de forma consistente.
4. Revisar la correspondencia de estados entre Android y PostgreSQL.
5. Probar concurrencia, límites de plazas, actualizaciones y restricciones de claves foráneas.
6. Usar HTTPS y gestionar las credenciales mediante variables de entorno o un sistema de secretos.
7. Crear pruebas automatizadas de los endpoints.

## 10. Organización del trabajo con Git

El equipo está formado por **tres personas** que desarrollan funcionalidades en ramas propias y después integran los cambios revisados.

Este repositorio contiene el **backend Spring Boot**; el proyecto Android se mantiene en un repositorio distinto. Un `merge` del repositorio Android **no incluye automáticamente** los cambios hechos aquí.

Antes de una integración:

- Comprobar que los cambios están confirmados mediante commits.
- Actualizar las referencias remotas con `git fetch`.
- Revisar posibles conflictos y duplicaciones de rutas.
- Hacer una copia de seguridad antes de operaciones delicadas.
- Probar la API y Android juntos antes de actualizar la rama principal.

No se deben subir contraseñas, archivos compilados, configuraciones personales del IDE ni volcados de bases de datos con información sensible.

## 11. Próximos pasos

- Conectar los botones de publicar, modificar y gestionar ofertas de empresa con los endpoints.
- Conectar la pantalla de candidaturas de empresa y sus filtros.
- Incorporar la identificación de usuario y permisos.
- Implementar la inscripción real desde Android.
- Conectar el perfil del estudiante.
- Documentar y probar el flujo completo entre estudiantes, empresas y centros educativos.

---

**FPConnect** · Proyecto académico de Formación Profesional · API REST en Java y Spring Boot.
