FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY .mvn .mvn
COPY mvnw pom.xml ./
COPY src src
RUN ./mvnw -q -B -DskipTests package \
 && java -Djarmode=tools -jar target/blackwater-station-0.1.0.jar extract --destination out

FROM eclipse-temurin:21-jre
RUN useradd --system app
WORKDIR /app
COPY --from=build /app/out ./
# A training run records loaded classes, so later starts skip that work.
RUN java -XX:ArchiveClassesAtExit=app.jsa -Dspring.context.exit=onRefresh -jar blackwater-station-0.1.0.jar \
 && chown -R app /app
USER app
ENV SPRING_PROFILES_ACTIVE=hosted
CMD ["java", "-XX:SharedArchiveFile=app.jsa", "-XX:TieredStopAtLevel=1", "-XX:MaxRAMPercentage=60", "-XX:+UseSerialGC", "-jar", "blackwater-station-0.1.0.jar"]
