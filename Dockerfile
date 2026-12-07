# =====================================================================
#  Imagen del sistema del club. Es UNA sola imagen porque es un monolito
#  modular: todos los módulos viven en el mismo programa (.jar).
#  Se construye en dos etapas para que la imagen final sea chica.
# =====================================================================

# ---- Etapa 1: compilar con el JDK completo y Maven --------------------
FROM eclipse-temurin:25-jdk AS compilacion
WORKDIR /fuente

# Primero solo lo que define las dependencias: si no cambia el pom.xml,
# Docker reutiliza esta capa y no vuelve a descargar todo.
COPY mvnw pom.xml ./
COPY .mvn .mvn
RUN chmod +x mvnw && ./mvnw -q -B dependency:go-offline

# Después el código. Las pruebas no se corren acá: necesitan Docker
# (Testcontainers). Se corren antes con ./mvnw verify.
COPY src src
RUN ./mvnw -q -B package -DskipTests

# ---- Etapa 2: ejecutar con solo el JRE ---------------------------------
FROM eclipse-temurin:25-jre
WORKDIR /app

# Usuario sin privilegios: si alguien vulnerara la app, no sería root.
RUN useradd --system --uid 10001 padel
COPY --from=compilacion /fuente/target/padel-*.jar app.jar
USER padel

EXPOSE 8080
ENV TZ=America/Argentina/Buenos_Aires
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
