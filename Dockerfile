# This image already contains Maven, so the build does not depend on downloading it.
FROM docker.io/library/maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
ENV MAVEN_OPTS="-Xmx512m"
COPY .mvn/build-settings.xml ./
COPY pom.xml ./
COPY src src
# Tries Google's copies of Maven Central (Asia, then US), then Central itself, because shared
# build machines are sometimes refused by Central with "429 Too Many Requests".
RUN for mirror in https://maven-central-asia.storage-download.googleapis.com/maven2 \
                  https://maven-central.storage-download.googleapis.com/maven2 \
                  https://repo.maven.apache.org/maven2; do \
      echo "Building with $mirror"; \
      MAVEN_MIRROR=$mirror mvn -B -ntp -s build-settings.xml -DskipTests package && exit 0; \
      sleep 5; \
    done; exit 1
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
