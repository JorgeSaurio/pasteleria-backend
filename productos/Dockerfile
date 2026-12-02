# =========================
# Etapa de compilación
# =========================
FROM maven:3.9.9-eclipse-temurin-21 AS build

WORKDIR /app

# Copiar primero el pom para aprovechar la caché de Docker
COPY pom.xml .
RUN mvn dependency:go-offline

COPY src ./src
RUN mvn clean package -DskipTests


# =========================
# Etapa de ejecución
# =========================
FROM eclipse-temurin:21-jre-alpine

WORKDIR /app

COPY --from=build /app/target/*.jar app.jar

EXPOSE 8081

# La wallet de Oracle (si se usa) se monta como volumen en /app/wallet; no va dentro de la imagen.
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
