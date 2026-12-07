# 3. Configuración del proyecto

## 3.1 `pom.xml`: qué librerías usa y cómo se compila

Maven lee este archivo para saber qué descargar y cómo armar el programa.

```xml
<parent>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-parent</artifactId>
    <version>4.2.0</version>
</parent>
```
**Herencia.** Nuestro proyecto hereda la configuración de Spring Boot 4.2.0. Lo más importante que trae son las **versiones compatibles** de cientos de librerías. Por eso, más abajo, las dependencias no llevan `<version>`: la decide el parent, y así nunca mezclás versiones que no se llevan bien.

```xml
<groupId>com.clubpadel</groupId>
<artifactId>padel</artifactId>
<version>0.1.0</version>
```
La identidad del proyecto. El paquete Java (`com.clubpadel.padel`) sale de juntar groupId y artifactId.

```xml
<properties>
    <java.version>25</java.version>
    <spring-modulith.version>2.2.0</spring-modulith.version>
</properties>
```
- `java.version`: el parent la usa para compilar con Java 25.
- `spring-modulith.version`: una variable nuestra, que se usa más abajo.

```xml
<dependencyManagement>
  <dependencies>
    <dependency>
      <groupId>org.springframework.modulith</groupId>
      <artifactId>spring-modulith-bom</artifactId>
      <version>${spring-modulith.version}</version>
      <type>pom</type>
      <scope>import</scope>
    </dependency>
```
Un **BOM** (*Bill of Materials*) es una lista de versiones. Spring Modulith no viene incluido en el parent de Boot, así que importamos su BOM. Así sus librerías tampoco necesitan `<version>`.

Las dependencias, agrupadas:

| Dependencia | Qué aporta |
|---|---|
| `spring-boot-starter-webmvc` | Servidor web (Tomcat) y los `@Controller` |
| `spring-boot-starter-thymeleaf` | El motor de plantillas HTML |
| `spring-boot-starter-validation` | Las anotaciones `@NotBlank`, `@Email`, `@Min` de los formularios |
| `spring-boot-starter-security` | Login, roles, cifrado de contraseñas y protección CSRF |
| `spring-boot-starter-data-jpa` | JPA/Hibernate y los repositorios |
| `spring-boot-starter-flyway` + `flyway-database-postgresql` | Las migraciones SQL. Desde Flyway 10, el soporte de cada base viene en una librería aparte |
| `postgresql` (`scope runtime`) | El driver JDBC. `runtime` = no lo usamos en el código, solo hace falta al ejecutar |
| `spring-modulith-starter-core` | Reconoce los módulos y los eventos |
| `spring-boot-starter-test` (`scope test`) | JUnit 5, AssertJ y Mockito. `test` = solo para las pruebas, no va en el programa final |
| `spring-boot-starter-webmvc-test`, `-security-test` | Ayudas para probar controladores y seguridad |
| `spring-modulith-starter-test` | `ApplicationModules.verify()` |
| `spring-boot-testcontainers` + `testcontainers-postgresql` | Levantan un PostgreSQL de verdad en Docker durante las pruebas |

```xml
<plugin>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-maven-plugin</artifactId>
</plugin>
```
Agrega dos cosas:
- el comando `spring-boot:run`;
- empaquetar todo en un único `.jar` ejecutable con `./mvnw package`, que después se corre con `java -jar target/padel-0.1.0.jar`.

## 3.2 `compose.yaml`: la base de datos en Docker

```yaml
services:
  db:                                 # nombre del servicio dentro de compose
    image: postgres:17                # imagen oficial de PostgreSQL 17
    container_name: padel-db          # nombre fijo, para usarlo en comandos (docker exec padel-db ...)
    restart: unless-stopped           # si la compu se reinicia, se vuelve a prender (salvo que la hayas parado)
    environment:                      # variables que lee la imagen de postgres al crearse
      POSTGRES_DB: padel              #   nombre de la base
      POSTGRES_USER: padel            #   usuario dueño
      POSTGRES_PASSWORD: ${DB_PASSWORD}  # la clave sale de tu .env (compose lo lee solo)
    ports:
      - "127.0.0.1:5432:5432"         # puerto de tu compu : puerto del contenedor.
                                      # 127.0.0.1 = solo desde esta compu, no desde la red
    volumes:
      - padel-datos:/var/lib/postgresql/data   # los datos viven en un volumen: sobreviven
                                               # si borrás el contenedor (no con down -v)
    healthcheck:                      # cómo saber si la base ya acepta conexiones
      test: ["CMD-SHELL", "pg_isready -U padel -d padel"]
      interval: 5s
      retries: 10

volumes:
  padel-datos:                        # declara el volumen con nombre
```

### El servicio `app` y el `Dockerfile`

`compose.yaml` también levanta el sistema:

```yaml
  app:
    build: .                         # construye la imagen con el Dockerfile de esta carpeta
    depends_on:
      db:
        condition: service_healthy   # espera a que la base pase el healthcheck
    environment:
      DB_HOST: db                    # dentro de compose, cada servicio se llama por su nombre
      DB_PASSWORD: ${DB_PASSWORD}    # las claves se pasan como variables de entorno
      ADMIN_EMAIL: ${ADMIN_EMAIL:-}  # :- = "si no está, vacío"
    ports:
      - "8080:8080"
```

**¿Por qué un solo Dockerfile y no uno por módulo?** Porque es un monolito modular: los módulos son paquetes dentro de **un** programa que genera **un** `.jar`. Un Dockerfile por módulo tendría sentido con microservicios, donde cada módulo es un programa aparte. Si algún día un módulo se separa, recién ahí tendría su propio Dockerfile.

El `Dockerfile` usa **dos etapas** (*multi-stage build*):

```dockerfile
FROM eclipse-temurin:25-jdk AS compilacion   # etapa 1: imagen con el JDK completo para compilar
WORKDIR /fuente
COPY mvnw pom.xml ./                         # primero solo lo que define las dependencias...
COPY .mvn .mvn
RUN chmod +x mvnw && ./mvnw -q -B dependency:go-offline   # ...y se descargan. Docker guarda esta
                                             # capa: si el pom.xml no cambia, no se vuelve a descargar
COPY src src                                 # después el código
RUN ./mvnw -q -B package -DskipTests         # arma target/padel-0.1.0.jar. Las pruebas se corren
                                             # aparte con ./mvnw verify (necesitan Docker)

FROM eclipse-temurin:25-jre                  # etapa 2: solo el JRE (más chico, sin compilador)
WORKDIR /app
RUN useradd --system --uid 10001 padel       # usuario sin privilegios
COPY --from=compilacion /fuente/target/padel-*.jar app.jar   # trae SOLO el .jar de la etapa 1
USER padel                                   # el programa no corre como root
EXPOSE 8080
ENV TZ=America/Argentina/Buenos_Aires
ENTRYPOINT ["java", "-jar", "/app/app.jar"]  # el comando que arranca el contenedor
```

`.dockerignore` lista lo que **no** se copia a la imagen. Lo más importante es que excluye `.env`: los secretos nunca quedan guardados dentro de la imagen, entran como variables de entorno al arrancar.

## 3.3 `.env` y `.env.example`: los secretos

- `.env` tiene las claves reales. **Está en `.gitignore`**: nunca se sube a Git. Si se subiera, cualquiera con acceso al repositorio tendría la clave de tu base.
- `.env.example` es la plantilla sin secretos, que sí se sube. Le muestra a otra persona qué variables tiene que definir.

| Variable | Uso |
|---|---|
| `DB_PASSWORD` | Clave de PostgreSQL. La usan compose, al crear la base, y Spring, al conectarse |
| `ADMIN_EMAIL`, `ADMIN_PASSWORD` | El primer administrador. Se crea solo si no existe ninguno |
| `DATOS_DEMO` | `true` = carga datos de ejemplo si la base no tiene socios |

## 3.4 `.gitignore`

```
target/          # lo que genera Maven: se recrea al compilar, no se versiona
.env             # secretos
*.sql.gz         # respaldos de la base: tienen datos personales de los socios
respaldo-*.sql
.vscode/ .idea/ *.iml .DS_Store   # archivos de editores y del sistema
```

## 3.5 `src/main/resources/application.properties`

Línea por línea:

```properties
spring.application.name=padel
```
El nombre del programa. Aparece en los registros (`[padel]`).

```properties
spring.config.import=optional:file:.env[.properties]
```
Le dice a Spring que también lea el archivo `.env` como si fuera un `.properties`:
- `optional:` hace que, si el archivo no existe, no falle;
- `[.properties]` le aclara el formato, porque la extensión `.env` no la reconoce.

Gracias a esto, `${DB_PASSWORD}` toma el valor de tu `.env`.

```properties
spring.datasource.url=jdbc:postgresql://${DB_HOST:localhost}:5432/padel
spring.datasource.username=padel
spring.datasource.password=${DB_PASSWORD}
```
Dónde está la base:
- `${DB_HOST:localhost}` significa "usá la variable `DB_HOST`; si no existe, `localhost`". Sirve para el día que la base esté en otro servidor.
- La clave **no está escrita acá**: viene de afuera.

```properties
spring.jpa.hibernate.ddl-auto=validate
```
Hibernate **no crea ni modifica tablas**: solo **valida** que coincidan con las entidades. Las tablas las crea Flyway. Si Hibernate tuviera permiso de cambiar tablas (`update`), un error en una entidad podría modificar la base de producción sin que nadie lo note.

```properties
spring.jpa.open-in-view=false
```
Por defecto, Spring deja abierta la conexión a la base mientras se dibuja la pantalla. Así una plantilla puede disparar consultas sin que te des cuenta, y eso es lento y difícil de seguir. Con `false`:
- todo se lee dentro del servicio;
- a la pantalla llegan records ya armados.

```properties
spring.flyway.enabled=true
```
Corre las migraciones al arrancar. Ya viene activado por defecto; lo dejamos escrito para que se vea.

```properties
spring.web.locale=es_AR
spring.web.locale-resolver=fixed
```
El idioma de la aplicación es español de Argentina, **siempre**, aunque el navegador pida otro. Afecta, entre otras cosas, a los mensajes de error estándar.

```properties
app.zona-horaria=America/Argentina/Buenos_Aires
```
Una propiedad **nuestra**: todo lo que empieza con `app.` lo inventamos nosotros. La lee `ConfiguracionReloj`.

```properties
app.admin.email=${ADMIN_EMAIL:}
app.admin.password=${ADMIN_PASSWORD:}
app.datos-demo=${DATOS_DEMO:false}
```
Toman los valores del `.env`. El `:` final sin nada quiere decir "si no está, vacío". Las lee `AdministradorInicial` y `DatosDemo` con `@Value("${app.admin.email}")`.

```properties
server.forward-headers-strategy=framework
```
Cuando el sistema está detrás de un túnel o de un proxy con HTTPS (Cloudflare, Caddy), el pedido le llega a Spring como `http://localhost:8080`. El proxy agrega cabeceras `X-Forwarded-Proto: https` y `X-Forwarded-Host` con la dirección original. Esta línea le dice a Spring que las use. Si no estuviera, al redirigir (por ejemplo, después del login) mandaría al usuario a `http://localhost:8080`, que en la computadora del cliente no existe.

Hay una propiedad que no está escrita y tiene valor por defecto: `app.tareas-automaticas`, que vale `true` si no se define. Las pruebas la ponen en `false` para que la tarea de ausentes no corra sola durante una prueba (capítulo 8).

## 3.6 `PadelApplication.java`

```java
package com.clubpadel.padel;                       // el paquete raíz: los módulos son sus subpaquetes

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication     // = "esto es una app Spring Boot": activa la configuración automática
                           //   y busca beans (@Service, @Controller...) en este paquete y sus subpaquetes
@EnableScheduling          // activa las tareas programadas (@Scheduled), que usa TareaAusentes
public class PadelApplication {

    public static void main(String[] args) {                 // donde empieza todo programa Java
        SpringApplication.run(PadelApplication.class, args); // arranca Spring, la base y el servidor web
    }
}
```

Como `@SpringBootApplication` busca beans **en su paquete y los de abajo**, esta clase tiene que estar en el paquete raíz. Si pusieras un módulo fuera de `com.clubpadel.padel`, Spring no lo encontraría.
