# This image already contains Maven, so the build does not depend on downloading it.
FROM docker.io/library/maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
ENV MAVEN_OPTS="-Xmx512m"
COPY pom.xml ./
# Fetch dependencies first, retrying in case the network blips. This layer is reused until pom.xml changes.
RUN for try in 1 2 3; do mvn -B -ntp dependency:go-offline && break; echo "Retrying downloads"; sleep 10; done
COPY src src
RUN for try in 1 2 3; do mvn -B -ntp -e -DskipTests package && break; [ "$try" = 3 ] && exit 1; echo "Retrying build"; sleep 10; done
RUN java -Djarmode=tools -jar target/blackwater-station-0.1.0.jar extract --destination out

FROM docker.io/library/eclipse-temurin:21-jre
RUN useradd --system app
WORKDIR /app
COPY --from=build /app/out ./
# A training run records loaded classes, so later starts skip that work.
RUN java -XX:ArchiveClassesAtExit=app.jsa -Dspring.context.exit=onRefresh -jar blackwater-station-0.1.0.jar \
 && chown -R app /app
USER app
ENV SPRING_PROFILES_ACTIVE=hosted
CMD ["java", "-XX:SharedArchiveFile=app.jsa", "-XX:TieredStopAtLevel=1", "-XX:MaxRAMPercentage=60", "-XX:+UseSerialGC", "-jar", "blackwater-station-0.1.0.jar"]
