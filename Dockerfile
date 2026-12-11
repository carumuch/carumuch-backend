FROM eclipse-temurin:17-jre

VOLUME /tmp

COPY build/libs/capstone-1.0.jar Capstone.jar

ENTRYPOINT ["java", "-jar", "Capstone.jar"]