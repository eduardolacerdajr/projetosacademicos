# syntax=docker/dockerfile:1
# Um unico Dockerfile para os quatro servicos. Escolha o servico com --build-arg SERVICO=<pasta em servicos/>.
#   Imagem:  docker build --build-arg SERVICO=projetos-service -t projetos-service .
#   Testes:  docker build --build-arg SERVICO=projetos-service --target test .

ARG SERVICO=projetos-service

# ---------- build: Java 11 e Maven fixos, iguais em qualquer maquina ----------
FROM maven:3.9-eclipse-temurin-11 AS build
ARG SERVICO
WORKDIR /src
# O pom vem antes do codigo: alterar so o codigo nao invalida o download de dependencias.
COPY servicos/${SERVICO}/pom.xml pom.xml
RUN --mount=type=cache,target=/root/.m2 mvn -B -q dependency:go-offline
COPY servicos/${SERVICO}/src src
RUN --mount=type=cache,target=/root/.m2 mvn -B package -DskipTests \
    && cp target/*.jar /src/app.jar

# ---------- test: so e executado quando pedido com --target test ----------
FROM build AS test
RUN --mount=type=cache,target=/root/.m2 mvn -B test

# ---------- runtime: apenas JRE e o jar ----------
FROM eclipse-temurin:11-jre AS runtime
WORKDIR /app
RUN useradd --system --uid 10001 app && mkdir -p /data && chown app /data
COPY --from=build /src/app.jar app.jar
USER app
# Os bancos SQLite ficam em /data (volume no docker-compose).
VOLUME /data
ENTRYPOINT ["java", "-jar", "/app/app.jar"]