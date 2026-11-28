# One Dockerfile for every service: the build stage compiles the whole reactor once (shared by all images through
# the build cache), the runtime stage copies the jar of SERVICE.
#   docker build --build-arg SERVICE=job-service -t ats-job-service .
FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /workspace
COPY pom.xml .
COPY libs/ats-common/pom.xml libs/ats-common/pom.xml
COPY libs/ats-contracts/pom.xml libs/ats-contracts/pom.xml
COPY services/identity-service/pom.xml services/identity-service/pom.xml
COPY services/job-service/pom.xml services/job-service/pom.xml
COPY services/candidate-service/pom.xml services/candidate-service/pom.xml
COPY services/interview-service/pom.xml services/interview-service/pom.xml
COPY services/notification-service/pom.xml services/notification-service/pom.xml
RUN --mount=type=cache,target=/root/.m2 mvn -q -B dependency:go-offline -DskipTests || true
COPY libs ./libs
COPY services ./services
RUN --mount=type=cache,target=/root/.m2 mvn -q -B package -DskipTests

FROM eclipse-temurin:21-jre-alpine
ARG SERVICE
WORKDIR /app
RUN addgroup -S ats && adduser -S ats -G ats && mkdir -p /app/data && chown -R ats:ats /app/data
COPY --from=build /workspace/services/${SERVICE}/target/app.jar app.jar
USER ats
EXPOSE 8080
# Small footprint for running the whole stack on a laptop; raise the container memory limit for production.
ENV JAVA_OPTS="-XX:MaxRAMPercentage=70 -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -Xss512k"
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
