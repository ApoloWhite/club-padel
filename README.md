# Club de pádel · Sistema de gestión

Sistema web para administrar un club de pádel:
- socios, profesores y categorías;
- planes de pases y cobros en cuotas;
- agenda semanal de clases;
- reservas con descuento de pases;
- ingreso en la cancha con el DNI y ausentes automáticos.

**Arquitectura:** monolito modular con Spring Boot 4 y Spring Modulith.
**Base de datos:** PostgreSQL 17 en Docker, con migraciones de Flyway.
**Pantallas:** Thymeleaf. **Seguridad:** Spring Security con tres roles.

> ¿Cómo se prende y se apaga? Paso a paso en [docs/levantar-y-apagar.md](docs/levantar-y-apagar.md).
> ¿Cómo se sube a GitHub sin las claves? [docs/git.md](docs/git.md).
> Pruebas con muchos usuarios a la vez: [docs/pruebas-de-carga.md](docs/pruebas-de-carga.md).
> Pruebas de seguridad (ataques): [docs/pruebas-de-seguridad.md](docs/pruebas-de-seguridad.md).
> Mostrarle al cliente y seguir probando a la vez: [docs/dos-versiones.md](docs/dos-versiones.md).
> ¿Querés entender cómo está hecho y poder hacerlo vos solo? Empezá por la guía: [docs/guia/README.md](docs/guia/README.md).
> ¿Cómo se usa día a día? [docs/manual-de-uso.md](docs/manual-de-uso.md).
> El modelo de datos está en [docs/modelo-er.md](docs/modelo-er.md).

---

## Qué necesitás

| Herramienta | Versión | Para qué |
|---|---|---|
| Java (JDK) | 25 | Compilar y ejecutar. `JAVA_HOME` tiene que apuntar al JDK 25 |
| Docker con Compose | cualquiera reciente | Levantar PostgreSQL y correr las pruebas |
| Maven | no hace falta instalarlo | El proyecto trae `./mvnw`, que lo descarga solo |

## Primera vez (todo con Docker, sin instalar Java)

```bash
cp .env.example .env          # y poné claves largas en DB_PASSWORD y ADMIN_PASSWORD
docker compose up --build -d  # construye la imagen del sistema y levanta base + sistema
```

Abrí <http://localhost:8080>. Los registros se ven con `docker compose logs -f app`, y se apaga con `docker compose stop`.

Explicado paso a paso, con los errores más comunes: [docs/levantar-y-apagar.md](docs/levantar-y-apagar.md).

Es **una sola imagen** (`Dockerfile` en la raíz) porque es un monolito modular: todos los módulos corren en el mismo programa.

## Primera vez (modo desarrollo, con Java 25)

```bash
# 1. Crear tu archivo de claves (nunca se sube a Git)
cp .env.example .env
#    Editá .env y poné claves largas en DB_PASSWORD y ADMIN_PASSWORD.
#    Con DATOS_DEMO=true se cargan datos de ejemplo la primera vez.

# 2. Levantar solo la base de datos
docker compose up -d db

# 3. Arrancar el sistema (la primera vez descarga dependencias y tarda)
./mvnw spring-boot:run
```

Abrí <http://localhost:8080> e ingresá con el `ADMIN_EMAIL` y la `ADMIN_PASSWORD` de tu `.env`.

## Usuarios de prueba

Para probar el sistema sin cargar nada a mano, poné `DATOS_DEMO=true` en tu `.env` **antes de levantarlo por primera vez**. Los usuarios se crean solos cuando la base no tiene socios.

Entrá en <http://localhost:8080> con cualquiera de estos:

| Rol | Email | Contraseña | Qué tiene para probar |
|---|---|---|---|
| **Admin** | el `ADMIN_EMAIL` de tu `.env` (`admin@club.com`) | la `ADMIN_PASSWORD` de tu `.env` | Todo el sistema: panel, socios, cobros, agenda… |
| **Profesora** | `lucia@club.com` | `demo12345` | Clases lunes, miércoles y viernes 18:00, y martes, jueves y sábado 9:00 |
| **Profesor** | `martin@club.com` | `demo12345` | Clases de lunes a viernes 20:00 |
| **Socia** | `ana@club.com` | `demo12345` | Pack 8 pagado al contado y una clase reservada: probá reservar y cancelar |
| **Socio** | `juan@club.com` | `demo12345` | Pack 4 en 2 cuotas: ve su cuota pendiente |
| **Socia** | `sofia@club.com` | `demo12345` | Sin plan: ve que no puede reservar |

DNI para probar la pantalla de la cancha (entrando como admin o profesor, **Menú → Cancha**):

| Socio | DNI |
|---|---|
| Ana Pérez | `30111222` |
| Juan Díaz | `31222333` |
| Sofía López | `32333444` |

Consejos:
- Para ver varias vistas a la vez, abrí una **ventana privada** por usuario: cada ventana guarda su propia sesión.
- Las contraseñas no se pueden leer en la base: se guardan cifradas. Si cambiás una y te la olvidás, el admin le pone una nueva desde **Editar → Cambiar contraseña**.
- **Antes de usar el sistema de verdad**, poné `DATOS_DEMO=false`, borrá la base con `docker compose down -v` y empezá limpio.

## Comandos útiles

| Comando | Qué hace |
|---|---|
| `./mvnw spring-boot:run` | Arranca el sistema en el puerto 8080 |
| `./mvnw verify` | Compila y corre **todas** las pruebas (necesita Docker) |
| `./mvnw test -Dtest=ModularidadTest` | Solo verifica que los módulos respeten sus límites |
| `docker compose up --build -d` | Reconstruye la imagen y levanta base + sistema |
| `docker compose up -d db` | Solo la base (para usar con `./mvnw spring-boot:run`) |
| `docker compose stop` | Apaga todo sin perder datos |
| `docker compose down -v` | **Borra** la base completa (para empezar de cero) |
| `docker exec -it padel-db psql -U padel padel` | Consola SQL de la base |

## Qué puede hacer cada rol

| Rol | Pantallas |
|---|---|
| **ADMIN** | Panel con los números del día, socios, profesores (y sus horarios), planes, cobros y cuotas, agenda, clases del día, devolución manual de pases, pantalla de la cancha |
| **PROFESOR** | Sus clases del día con los anotados y la pantalla de la cancha |
| **SOCIO** | Su plan y sus pases, sus cuotas, reservar y cancelar clases, su historial |

## Estructura

```
src/main/java/com/clubpadel/padel/
├── PadelApplication.java   arranque
├── compartido/             piezas que usan todos (errores, formatos, reloj)
├── usuarios/               cuentas, roles y seguridad
├── socios/                 socios y categorías
├── profesores/             profesores y sus horarios de trabajo
├── planes/                 catálogo de planes y pases de cada socio
├── cobros/                 cobros y cuotas
├── agenda/                 horarios semanales de clase
├── reservas/               reservas, ingreso en la cancha y ausentes
├── panel/                  inicio del administrador (solo lee de los demás)
└── demo/                   datos de ejemplo
src/main/resources/
├── application.properties  configuración
├── db/migration/           tablas (Flyway)
├── templates/              pantallas (Thymeleaf)
└── static/                css/app.css (estilos), js/filtros.js (filtro instantáneo),
                            img/iconos.svg (iconos)
src/test/java/...           pruebas
```

En cada módulo:
- la **raíz del paquete** es su API pública (servicios, records y eventos);
- `internal/` guarda las entidades y los repositorios, que ningún otro módulo puede usar;
- `web/` guarda los controladores.

`ModularidadTest` falla si algún módulo rompe esa regla.
