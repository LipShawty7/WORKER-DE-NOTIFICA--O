FROM openjdk:21-jdk-slim

WORKDIR /app

# Dependências (JARs)
COPY lib/ ./lib/

# Código fonte
COPY src/ ./src/

# Compila todos os .java
RUN javac -cp "lib/*" -d . src/*.java

# Inicia o worker
CMD ["sh", "-c", "java -cp '.:lib/*' Worker"]
