# YC Suite 发行版编排（由 install.sh 生成，勿手改结构）
services:
  yc-mysql:
    image: mysql:8.0
    container_name: yc-mysql
    restart: always
    command: --character-set-server=utf8mb4 --collation-server=utf8mb4_unicode_ci
    environment:
      MYSQL_ROOT_PASSWORD: ${MYSQL_ROOT_PWD}
      MYSQL_DATABASE: yc_suite
      MYSQL_USER: ${YC_DB_USER}
      MYSQL_PASSWORD: ${YC_DB_PWD}
      TZ: Asia/Shanghai
    volumes:
      - ./data/mysql:/var/lib/mysql
    healthcheck:
      test: ["CMD", "mysqladmin", "ping", "-h", "127.0.0.1", "-uroot", "-p${MYSQL_ROOT_PWD}"]
      interval: 10s
      timeout: 5s
      retries: 20

  yc-redis:
    image: redis:7-alpine
    container_name: yc-redis
    restart: always
    command: redis-server --requirepass ${YC_REDIS_PWD}
    volumes:
      - ./data/redis:/data
    healthcheck:
      test: ["CMD", "redis-cli", "-a", "${YC_REDIS_PWD}", "ping"]
      interval: 10s
      timeout: 5s
      retries: 20

  yc-api:
    build:
      context: .
      dockerfile: Dockerfile.app
    container_name: yc-api
    restart: always
    depends_on:
      yc-mysql:
        condition: service_healthy
      yc-redis:
        condition: service_healthy
    environment:
      SPRING_PROFILES_ACTIVE: prod
      SPRING_FLYWAY_ENABLED: "true"
      YC_DB_URL: jdbc:mysql://yc-mysql:3306/yc_suite?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true&useSSL=false
      YC_DB_USER: ${YC_DB_USER}
      YC_DB_PWD: ${YC_DB_PWD}
      YC_REDIS_HOST: yc-redis
      YC_REDIS_PORT: "6379"
      YC_REDIS_PWD: ${YC_REDIS_PWD}
      YC_JWT_SECRET: ${YC_JWT_SECRET}
      YC_ADMIN_PWD: ${YC_ADMIN_PWD}
      YC_CORS_ORIGINS: ${YC_CORS_ORIGINS}
      YC_LICENSE_PATH: /app/license.lic
      YC_UPLOAD_LOCAL_PATH: /app/uploads
      TZ: Asia/Shanghai
      JAVA_OPTS: -Xms256m -Xmx768m
    volumes:
      - ./logs:/app/logs
      - ./uploads:/app/uploads
      - ./license.lic:/app/license.lic:ro

  yc-web:
    image: nginx:1.25-alpine
    container_name: yc-web
    restart: always
    depends_on:
      - yc-api
    ports:
      - "__HTTP_PORT__:80"
    volumes:
      - ./nginx.conf:/etc/nginx/conf.d/default.conf:ro
      - ./app/dist:/usr/share/nginx/html:ro
