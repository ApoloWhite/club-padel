# 1. Preparar la computadora

## 1.1 Qué hay que instalar y por qué

| Herramienta | Para qué sirve en este proyecto |
|---|---|
| **JDK 25** (Java Development Kit) | Trae el compilador `javac` y la máquina virtual que ejecuta el programa. Usamos Java 25 porque trae los `record`, `getFirst()` en listas, el `instanceof` con variable y otras ayudas que hacen el código más corto |
| **Docker** | Corre programas dentro de "contenedores" aislados. Lo usamos para PostgreSQL: no tenés que instalar la base en tu sistema. Con un comando la prendés y con otro la borrás |
| **Docker Compose** | Describe en un archivo (`compose.yaml`) qué contenedores levantar y con qué configuración |
| **Maven** | Descarga las librerías (dependencias), compila, corre las pruebas y arma el programa. No lo instalás: el proyecto trae `mvnw` (*Maven Wrapper*), que lo descarga solo en la versión correcta |
| **Un editor** | IntelliJ IDEA Community o VS Code con el "Extension Pack for Java". Abrí la carpeta del proyecto y el editor detecta el `pom.xml` |

### Cómo verificar

```bash
echo $JAVA_HOME           # tiene que apuntar a un JDK 25
$JAVA_HOME/bin/java -version
docker --version
docker compose version
```

En tu computadora el comando `java` a secas responde Java 21. Pero `JAVA_HOME` apunta a `/usr/lib/jvm/java-25-openjdk`, porque está en `~/.bashrc`. `./mvnw` usa `JAVA_HOME`, así que compila con Java 25. Si alguna vez ves un error que dice `release version 25 not supported`, significa que `JAVA_HOME` no apunta al JDK 25.

## 1.2 Cómo se creó el proyecto

El esqueleto se puede generar en <https://start.spring.io> con estos datos:

| Campo | Valor |
|---|---|
| Project | Maven |
| Language | Java |
| Spring Boot | 4.2.0 |
| Group | `com.clubpadel` |
| Artifact | `padel` |
| Packaging | Jar |
| Java | 25 |
| Dependencias | Spring Web, Thymeleaf, Validation, Spring Security, Spring Data JPA, Flyway Migration, PostgreSQL Driver, Spring Modulith, Testcontainers |

Eso genera:
- el `pom.xml`;
- el `mvnw`;
- la clase `PadelApplication`;
- la carpeta `src/`.

Todo lo demás lo escribimos nosotros. El `mvnw` también se puede generar con `mvn -N wrapper:wrapper` si tenés Maven instalado; así se hizo acá.

## 1.3 Arrancar el proyecto

```bash
cp .env.example .env     # y editás las claves
docker compose up -d     # prende PostgreSQL
./mvnw spring-boot:run   # compila y arranca en http://localhost:8080
```

Qué pasa cuando arranca, en orden:

1. Maven compila el código de `src/main/java`.
2. Spring Boot lee `application.properties`, y este a su vez importa tu `.env`.
3. Se conecta a PostgreSQL con la clave de `DB_PASSWORD`.
4. **Flyway** revisa la tabla `flyway_schema_history` y aplica las migraciones que falten, `V1` y `V2`.
5. **Hibernate** compara cada `@Entity` con su tabla (`ddl-auto=validate`). Si algo no coincide, el arranque se frena con un error que dice qué columna falta o qué tipo no encaja.
6. Se crean todos los beans: servicios, repositorios y controladores.
7. Corre `AdministradorInicial`, que crea el admin si no existe.
8. Corre `DatosDemo`, que carga datos de ejemplo si está activado y la base no tiene socios.
9. Tomcat (el servidor web que viene adentro) empieza a escuchar en el puerto 8080.

Para frenar el sistema: `Ctrl + C` en la terminal donde corre.

## 1.4 Problemas comunes

| Síntoma | Causa y solución |
|---|---|
| `Connection refused ... 5432` | La base no está prendida: `docker compose up -d` |
| `password authentication failed` | Cambiaste `DB_PASSWORD` después de crear la base. La base guarda la clave que tenía la primera vez. Volvé a la clave anterior o borrá la base con `docker compose down -v` (perdés los datos) |
| `Schema-validation: missing column` | Una entidad Java tiene un campo que no está en ninguna migración. Agregá una migración nueva (capítulo 4) |
| `Port 8080 already in use` | Ya hay otra copia corriendo. Cerrala, o arrancá con `./mvnw spring-boot:run -Dspring-boot.run.arguments=--server.port=8081` |
| Las pruebas fallan con `Could not find a valid Docker environment` | Docker no está corriendo o tu usuario no tiene permiso para usarlo |
