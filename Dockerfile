# =====================================================
# SICA-QR · Imagen para desplegar en la nube (Render u otro)
# Etapa 1: Maven compila y empaqueta el JAR ejecutable.
# Etapa 2: solo Java ejecuta el JAR (imagen más liviana).
# =====================================================

FROM maven:3.9-eclipse-temurin-21 AS compilacion
WORKDIR /app
COPY pom.xml .
COPY src ./src
# Las pruebas se ejecutan antes en VS Code (Testing) o con .\mvnw.cmd test
RUN mvn -B -DskipTests package

FROM eclipse-temurin:21-jre
WORKDIR /app
# Hora de Perú: la clasificación de puntual / tardanza depende de la hora del servidor
ENV TZ=America/Lima
RUN useradd --system --create-home sicaqr
COPY --from=compilacion /app/target/sica-qr-*.jar app.jar
RUN mkdir -p fotos justificaciones logs && chown -R sicaqr /app
# La aplicación no corre como administrador del sistema
USER sicaqr
EXPOSE 8080
ENTRYPOINT ["java", "-Duser.timezone=America/Lima", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
