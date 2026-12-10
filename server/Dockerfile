# 后端镜像：多阶段构建，构建期用 Maven + JDK17，运行期只留 JRE
# 构建上下文为 server/ 目录（见 docker-compose.yml）

FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build
ENV TZ=Asia/Shanghai

# 先只拷 pom，利用层缓存把依赖下载与源码变更解耦
COPY pom.xml ./
RUN --mount=type=cache,target=/root/.m2 \
    mvn -B -q dependency:go-offline

COPY src ./src
RUN --mount=type=cache,target=/root/.m2 \
    mvn -B -q clean package -DskipTests

# ---------- 运行阶段 ----------
FROM eclipse-temurin:17-jre
ENV TZ=Asia/Shanghai \
    LANG=C.UTF-8 \
    JAVA_OPTS="-Xms256m -Xmx512m"
WORKDIR /app
COPY --from=build /build/target/group-purchase-server-1.0.0.jar app.jar
EXPOSE 8080
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -Duser.timezone=Asia/Shanghai -Dfile.encoding=UTF-8 -jar app.jar"]
