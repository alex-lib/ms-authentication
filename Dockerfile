FROM openjdk:21-oracle

WORKDIR /mc-authentication

COPY target/authentication-0.0.1-SNAPSHOT.jar authentication.jar

CMD ["java", "-jar", "authentication.jar"]