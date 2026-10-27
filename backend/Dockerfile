# Image légère : JRE seul (pas besoin du JDK complet pour exécuter un JAR déjà construit)
FROM eclipse-temurin:17-jre-jammy

WORKDIR /app

# Le JAR a déjà été produit par Maven/Jenkins avant ce Dockerfile — on le copie tel quel
COPY target/*.jar app.jar

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "app.jar"]
