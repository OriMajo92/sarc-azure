# ==========================================
# Etapa 1: Compilación del JAR con Maven y JDK 17
# ==========================================
FROM maven:3.9.9-eclipse-temurin-17-alpine AS build
WORKDIR /app

COPY pom.xml .
RUN mvn dependency:go-offline -B

COPY src ./src
RUN mvn clean package -DskipTests -B

# ==========================================
# Etapa 2: Imagen liviana de producción (JRE 17)
# ==========================================
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app

RUN apk add --no-cache tzdata \
    && addgroup -S sarc \
    && adduser -S sarc -G sarc

ENV TZ=America/Bogota
ENV PORT=8080

COPY --from=build /app/target/*.jar app.jar
RUN chown sarc:sarc app.jar

USER sarc
EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=5s --start-period=40s --retries=3 \
  CMD wget --no-verbose --tries=1 --spider "http://localhost:${PORT}/api/health" || exit 1

ENTRYPOINT ["sh", "-c", "java ${JAVA_OPTS:-} -Duser.timezone=America/Bogota -jar app.jar"]