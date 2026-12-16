FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build
# 先拷 pom 再拷源码，利用 docker 层缓存，改代码不用重下依赖
COPY pom.xml .
COPY yc-common/pom.xml yc-common/
COPY yc-framework/pom.xml yc-framework/
COPY yc-modules/pom.xml yc-modules/
COPY yc-api/pom.xml yc-api/
RUN mvn -q -B dependency:go-offline || true
COPY . .
RUN mvn -q -B -DskipTests package

FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /build/yc-api/target/yc-api.jar app.jar
ENV TZ=Asia/Shanghai
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
