# Sistema de Citas Médicas

Aplicación web para la **gestión de citas médicas**: los pacientes se registran, reservan citas con doctores según especialidad y horario, y pagan en línea; los doctores consultan su agenda y los administradores gestionan doctores, especialidades, horarios, pacientes asegurados y reportes.

Incluye además un **asistente (bot)** para pacientes, reportes en **PDF** (JasperReports) y pagos con **Stripe**.

---

## Tabla de contenidos

- [Características](#-características)
- [Tecnologías](#-tecnologías)
- [Arquitectura y estructura](#-arquitectura-y-estructura)
- [Requisitos previos](#-requisitos-previos)
- [Configuración](#-configuración)
- [Ejecución](#-ejecución)
- [Base de datos](#-base-de-datos)
- [Roles y seguridad](#-roles-y-seguridad)
- [API REST](#-api-rest)
- [Páginas del frontend](#-páginas-del-frontend)
- [Pruebas](#-pruebas)
- [CI/CD](#-cicd)
- [Notas y mejoras pendientes](#-notas-y-mejoras-pendientes)

---

## Características

**Pacientes**
- Registro e inicio de sesión.
- Reserva de citas por especialidad, doctor, fecha y hora (bloques de 30 min, hasta 60 días de anticipación).
- Pago de la cita en línea (Stripe) y consulta del estado del pago.
- Consulta y cancelación de sus citas (*Mis citas*).
- Asistente virtual integrado en la web (widget de chat).

**Doctores**
- Inicio de sesión propio y cambio de contraseña.
- Agenda de **citas del día** y opción de marcar citas como completadas.

**Administradores**
- CRUD de doctores (con foto en Supabase Storage), especialidades (con precio) y horarios.
- Gestión del estado de las citas del día y de los pagos.
- Validación de pacientes **asegurados** (tipo y nro. de seguro).
- Reportes y estadísticas: afluencia, citas por doctor, pacientes e ingresos por especialidad.
- Exportación de reportes en **PDF**.

---

## Tecnologías

| Capa | Tecnología |
|---|---|
| Backend | Java 17, Spring Boot 4.0.6 (Web, Data JPA, Validation, Security) |
| Autenticación | JWT (jjwt 0.11.5) + BCrypt |
| Base de datos | PostgreSQL (Supabase, vía connection pooler) |
| Almacenamiento | Supabase Storage (fotos de doctores) |
| Pagos | Stripe (`stripe-java` 24.0.0) |
| Reportes | JasperReports 7.0.1 (`.jrxml` → PDF) |
| Frontend | HTML, CSS y JavaScript vanilla (servido desde `static/`) |
| Despliegue | Docker (multi-stage), Render |
| Utilidades | Lombok, Maven Wrapper |

---

## Arquitectura y estructura

Monolito en capas: **Controller → Service → Repository → Model**, con el frontend estático servido por el mismo Spring Boot.

```
Sistema_Citas/
├── .github/workflows/db-backup.yml      # Respaldo automático del esquema de BD
├── supabase/
│   ├── config.toml
│   └── migrations/                      # Esquema inicial y esquema actualizado
├── src/
│   ├── main/
│   │   ├── java/utp/citas/citas/
│   │   │   ├── config/                  # Security, Stripe, Clock
│   │   │   ├── controller/              # Endpoints REST
│   │   │   ├── exception/               # GlobalExceptionHandler
│   │   │   ├── model/                   # Entidades JPA y DTOs
│   │   │   ├── repository/              # Repositorios Spring Data
│   │   │   ├── security/                # JwtService, JwtAuthFilter
│   │   │   └── service/ (+ impl/)       # Lógica de negocio
│   │   └── resources/
│   │       ├── application.properties
│   │       ├── reportes/                # Plantillas JasperReports (.jrxml)
│   │       └── static/                  # Frontend (html, css, js)
│   └── test/java/utp/citas/citas/       # Pruebas
├── Dockerfile
├── mvnw / mvnw.cmd
└── pom.xml
```

---

## Requisitos previos

- **JDK 17**
- **Maven** (o usar el wrapper incluido `./mvnw`)
- Un proyecto de **Supabase** (PostgreSQL + Storage con un bucket llamado `doctores`)
- Una cuenta de **Stripe** (clave secreta de pruebas)
- *(Opcional)* Docker

---

## Configuración

La aplicación lee su configuración desde **variables de entorno** (ver `application.properties`):

| Variable | Obligatoria | Descripción |
|---|:---:|---|
| `DB_URL` | ✅ | URL JDBC de PostgreSQL, p. ej. `jdbc:postgresql://<host>:6543/postgres` |
| `DB_USERNAME` | ✅ | Usuario de la base de datos |
| `DB_PASSWORD` | ✅ | Contraseña de la base de datos |
| `SUPABASE_URL` | ✅ | URL del proyecto Supabase |
| `SUPABASE_SECRET_KEY` | ✅ | Clave secreta de Supabase |
| `SUPABASE_JWT_KEY` | ✅ | Clave usada para Supabase Storage |
| `STRIPE_SECRET_KEY` | ✅ | Clave secreta de Stripe |
| `BOT_JWT_SECRET` | ✅ | Secreto para firmar los JWT. **La app no arranca sin él**; usa una cadena larga y aleatoria |

Otros parámetros fijos: tamaño máximo de archivo 5 MB, pool Hikari de 5 conexiones, `ddl-auto=validate` y JWT con vigencia de 8 horas.

Ejemplo (Linux/macOS):

```bash
export DB_URL="jdbc:postgresql://aws-0-xx.pooler.supabase.com:6543/postgres"
export DB_USERNAME="postgres.xxxxx"
export DB_PASSWORD="********"
export SUPABASE_URL="https://xxxxx.supabase.co"
export SUPABASE_SECRET_KEY="********"
export SUPABASE_JWT_KEY="********"
export STRIPE_SECRET_KEY="sk_test_********"
export BOT_JWT_SECRET="un-secreto-largo-y-aleatorio"
```

> Nunca subas credenciales al repositorio.

---

## Ejecución

### Local con Maven

```bash
git clone <url-del-repositorio>
cd Sistema_Citas

./mvnw spring-boot:run
```

Abre <http://localhost:8087/index.html>.

### Generar el JAR

```bash
./mvnw clean package
java -jar target/Citas-0.0.1-SNAPSHOT.jar
```

### Con Docker

```bash
docker build -t sistema-citas .

docker run -p 8080:8080 \
  -e PORT=8080 \
  -e DB_URL=... -e DB_USERNAME=... -e DB_PASSWORD=... \
  -e SUPABASE_URL=... -e SUPABASE_SECRET_KEY=... -e SUPABASE_JWT_KEY=... \
  -e STRIPE_SECRET_KEY=... -e BOT_JWT_SECRET=... \
  sistema-citas
```

La imagen final usa `eclipse-temurin:17-jre` e instala `fontconfig`, `libfreetype6` y `fonts-dejavu-core`, necesarios para que JasperReports genere los PDF.

### Comprobar que está activo

```
GET /api/health
```

---

## Base de datos

El esquema está en `supabase/migrations/`:

- `20260920174209_esquema_inicial.sql`: esquema inicial.
- `esquema_actualizado.sql`: volcado más reciente (generado automáticamente por CI).

Tablas principales: `pacientes`, `doctores`, `especialidades`, `horarios`, `citas`, `pagos` y `precios`.

Como Hibernate corre con `ddl-auto=validate`, **las tablas deben existir antes de iniciar la app**. Aplica el esquema en tu base de datos (por ejemplo con el CLI de Supabase o ejecutando el SQL en el editor de Supabase).

---

## Roles y seguridad

Autenticación **stateless con JWT**. El token incluye el claim `rol` y como *subject* el id del paciente o doctor.

| Rol | Acceso restringido |
|---|---|
| `PACIENTE` | `/api/bot/**` |
| `DOCTOR` | `/api/doctor/**` |
| `ADMIN` | `/api/admin/**`, `PATCH /api/pagos/{id}/estado`, `GET /api/pagos/estado/**` |

El resto de rutas está actualmente abierto (`permitAll`). Las contraseñas se almacenan con **BCrypt**.

---

## API REST

Resumen de los endpoints principales (prefijo `/api`):

| Recurso | Endpoints |
|---|---|
| **Pacientes** `/pacientes` | `GET /`, `POST /registrar`, `POST /login`, `GET /{id}/asegurado` |
| **Doctores** `/doctores` | `POST /login`, `GET /`, `GET /activos`, `GET /{id}`, `GET /especialidad/{id}`, `GET /{id}/horarios`, `GET /{id}/horarios/{dia}`, `POST /`, `PUT /{id}`, `DELETE /{id}` |
| **Especialidades** `/especialidades` | `GET /`, `GET /activas`, `GET /{id}`, `POST /`, `PUT /{id}`, `PUT /{id}/activar`, `DELETE /{id}` |
| **Horarios** `/horarios` | `GET /`, `GET /doctor/{idDoctor}`, `POST /`, `DELETE /{id}` |
| **Citas** `/citas` | `POST /`, `GET /paciente/{idPaciente}`, `GET /ocupadas`, `DELETE /{id}` |
| **Pagos** `/pagos` | `POST /`, `POST /stripe`, `GET /{id}`, `GET /cita/{idCita}`, `GET /paciente/{idPaciente}`, `GET /estado/{estado}`, `PATCH /{id}/estado` |
| **Fotos** `/fotos` | `POST /doctores`, `DELETE /doctores` |
| **Reportes** `/reportes` | `GET /afluencia`, `/estadisticas/doctores-citas`, `/estadisticas/pacientes-especialidad`, `/estadisticas/ingresos-especialidad` y PDFs: `/doctores/pdf`, `/especialidades/pdf`, `/horarios/pdf`, `/consulta3/pdf`, `/citas/{id}/pdf`, `/pacientes-especialidad/{id}/pdf`, `/estadisticas/doctores-citas/pdf` |
| **Admin** (rol ADMIN) | `GET /admin/citas`, `PATCH /admin/citas/{id}/estado`, `GET /admin/pacientes`, `PATCH /admin/pacientes/{id}/asegurado` |
| **Doctor** (rol DOCTOR) | `GET /doctor/citas`, `PATCH /doctor/citas/{id}/completar`, `POST /doctor/password` |
| **Bot** (rol PACIENTE) | `GET /bot/catalogo`, `/bot/doctores`, `/bot/disponibilidad`, `/bot/mis-citas`, `/bot/contexto`; `POST /bot/reservas/validar`; `DELETE /bot/citas/{id}` |
| **Health** | `GET /health` |

Los errores se devuelven con el formato `{"mensaje": "..."}` (manejados por `GlobalExceptionHandler`).

---

## Páginas del frontend

Servidas desde `src/main/resources/static/`:

| Página | Descripción |
|---|---|
| `index.html` | Inicio, login y registro |
| `citas.html` | Reserva de citas |
| `miscitas.html` | Citas del paciente |
| `pago.html` | Pago de la cita |
| `doctor-citas.html` | Agenda del día del doctor |
| `admin-citas.html` | Citas del día (admin) |
| `doctores.html`, `especialidades.html`, `horarios.html` | Gestión administrativa |
| `estadisticas.html` | Reportes y gráficas |
| `servicios.html`, `sobre_nosotros.html`, `mision.html`, `vision.html`, `preguntas_frecuentes.html` | Páginas informativas |

El widget del bot se carga con `js/bot/bot-widget.js`. La URL del servicio del bot (un servicio Python independiente) se define en `js/comun/configuracion.js` (`BOT_URL`).

---

## Pruebas

```bash
./mvnw test
```

Cobertura actual de pruebas: servicio de asegurados, citas de asegurados, citas del día, credenciales y cuenta de doctor, horarios por día, `JwtService`, `PagoService` e integridad de relaciones.

> Las pruebas que levantan el contexto de Spring (`CitasApplicationTests`) necesitan las variables de entorno de la sección de configuración.

---

## CI/CD

El workflow `.github/workflows/db-backup.yml` se ejecuta en cada *push* a `main`/`master`: vuelca el esquema de la base de datos remota de Supabase y lo guarda en `supabase/migrations/esquema_actualizado.sql` en la rama `db-backup`.

Requiere el *secret* de GitHub `SUPABASE_ACCESS_TOKEN`.

---

## Notas y mejoras pendientes

- **Seguridad:** solo algunas rutas exigen rol; el resto está abierto. Se recomienda cerrar el acceso (autenticación y propiedad de recursos) en una segunda fase.
- **Bot:** el asistente depende de un servicio externo en Python (`bot-core`) que no forma parte de este repositorio.
- **Limpieza del repo:** hay un archivo con nombre extraño en la raíz (`et GIT_COMMITTER_DATE=...`) que parece una salida accidental de `git log`; conviene eliminarlo.
- **Puertos:** el puerto por defecto es `8087`, mientras que el `Dockerfile` expone `8080`; define `PORT` al desplegar para que coincidan.

---

## Autores

Proyecto académico — UTP. Jheins Fiestas, Rosa vivas, Alessandro Zúñiga, Andrés Espinal.
