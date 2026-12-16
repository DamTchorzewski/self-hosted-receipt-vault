# syntax=docker/dockerfile:1
# OwnLedger: one image with the API and the web app. Built by `pnpm build:image` and by release.yml
# (linux/amd64 + linux/arm64). Standard: reops/standards/java.md (Docker).

# 1. The web app (Vue): static files that the API serves.
FROM node:22.24.0-trixie-slim AS web
WORKDIR /src
RUN corepack enable
COPY package.json pnpm-lock.yaml pnpm-workspace.yaml ./
COPY web/package.json web/
RUN --mount=type=cache,id=pnpm,target=/root/.local/share/pnpm/store \
    pnpm install --frozen-lockfile --filter @ownledger/web --ignore-scripts
COPY web/ web/
RUN pnpm --filter @ownledger/web build

# 2. The API (Spring Boot), with the web app copied into its static resources; the jar is split into layers so
#    an update downloads only the application layer.
FROM eclipse-temurin:26.0.2.1_1-jdk-noble AS api
WORKDIR /src
COPY gradlew settings.gradle.kts build.gradle.kts gradle.properties ./
COPY gradle/ gradle/
COPY backend/build.gradle.kts backend/gradle.lockfile backend/
RUN --mount=type=cache,id=gradle,target=/root/.gradle sh gradlew --no-daemon -q :backend:dependencies > /dev/null
COPY backend/src/main backend/src/main
COPY --from=web /src/web/dist /web-dist
RUN --mount=type=cache,id=gradle,target=/root/.gradle \
    sh gradlew --no-daemon -q :backend:bootJar -PwebDist=/web-dist \
    && java -Djarmode=tools -jar backend/build/libs/ownledger.jar extract --layers --launcher --destination /app

# 3. The runtime: a JRE, curl for the health check, Tesseract with Polish and English for OCR (ADR 0007),
#    a non-root user.
FROM eclipse-temurin:26.0.2.1_1-jre-noble
ARG VERSION=dev
LABEL org.opencontainers.image.title="OwnLedger" \
      org.opencontainers.image.description="Self-hosted receipt, warranty, and asset TCO tracker powered by OCR and local AI." \
      org.opencontainers.image.source="https://github.com/DamTchorzewski/self-hosted-receipt-vault" \
      org.opencontainers.image.licenses="MIT" \
      org.opencontainers.image.vendor="DamReboot IT Damian Chabracki" \
      org.opencontainers.image.version="${VERSION}"
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl tesseract-ocr tesseract-ocr-pol tesseract-ocr-eng \
    && rm -rf /var/lib/apt/lists/* \
    && groupadd --system --gid 10001 ownledger \
    && useradd --system --uid 10001 --gid ownledger --home-dir /app --shell /usr/sbin/nologin ownledger \
    && mkdir -p /data && chown ownledger:ownledger /data
WORKDIR /app
COPY --from=api /app/dependencies/ ./
COPY --from=api /app/spring-boot-loader/ ./
COPY --from=api /app/snapshot-dependencies/ ./
COPY --from=api /app/application/ ./
USER ownledger
ENV SPRING_PROFILES_ACTIVE=container \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"
EXPOSE 8080
VOLUME ["/data"]
HEALTHCHECK --interval=15s --timeout=3s --start-period=60s --retries=5 \
    CMD curl -fsS http://localhost:8080/actuator/health/readiness || exit 1
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
