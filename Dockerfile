# Stage 1: Build Angular SPA
FROM node:22-alpine AS frontend-build
WORKDIR /app/frontend
COPY frontend/package*.json ./
RUN npm ci
COPY frontend/ ./
RUN npm run build -- --configuration production

# Stage 2: Copy Angular static assets into Spring Boot and build JAR
FROM maven:3.9.9-eclipse-temurin-21-alpine AS backend-build
WORKDIR /app/backend
COPY backend/pom.xml ./
RUN mvn dependency:go-offline -B
COPY backend/src ./src
COPY --from=frontend-build /app/frontend/dist/vayumitra-frontend/browser ./src/main/resources/static
RUN mvn package -DskipTests -B

# Stage 3: Minimal JRE runtime tuned for Render 512 MB free tier
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=backend-build /app/backend/target/vayumitra-backend-1.0.0.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-Xmx350m", "-XX:+UseSerialGC", "-Djava.security.egd=file:/dev/urandom", "-jar", "app.jar"]
