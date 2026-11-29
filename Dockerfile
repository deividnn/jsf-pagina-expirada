# ==============================================================================
# Stage 1 (builder): compila e empacota o arquivo WAR usando Maven 3.9 + JDK 25
# ==============================================================================
FROM maven:3.9-eclipse-temurin-25 AS builder

# Define o diretório de trabalho dentro do container de build
WORKDIR /app

# Copia apenas o pom.xml primeiro para aproveitar cache de camadas do Docker/BuildKit
COPY pom.xml .

# Baixa previamente todas as dependências Maven em modo batch (-B)
RUN mvn dependency:go-offline -B

# Copia o código-fonte da aplicação
COPY src ./src

# Gera o artefato target/pagina-expirada.war (testes são executados no pipeline mvn verify)
RUN mvn clean package -DskipTests -B

# ==============================================================================
# Stage 2 (runtime): imagem enxuta com Apache Tomcat 11 + JRE 25
# ==============================================================================
FROM tomcat:11-jre25

# Remove aplicações padrão do Tomcat para manter a imagem limpa e segura
RUN rm -rf /usr/local/tomcat/webapps/*

# Copia o WAR gerado no stage anterior preservando o context path /pagina-expirada
COPY --from=builder /app/target/pagina-expirada.war /usr/local/tomcat/webapps/pagina-expirada.war

# Documenta a porta HTTP padrão exposta pelo Tomcat
EXPOSE 8080

# Inicia o servidor Tomcat em primeiro plano
CMD ["catalina.sh", "run"]
