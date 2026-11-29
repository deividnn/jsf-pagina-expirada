FROM maven:3.9-eclipse-temurin-25 AS builder

WORKDIR /app
COPY pom.xml .
RUN mvn dependency:go-offline -B

COPY src ./src
RUN mvn clean package -DskipTests -B

FROM tomcat:11-jre25

RUN rm -rf /usr/local/tomcat/webapps/*
COPY --from=builder /app/target/pagina-expirada.war /usr/local/tomcat/webapps/pagina-expirada.war

EXPOSE 8080
CMD ["catalina.sh", "run"]
