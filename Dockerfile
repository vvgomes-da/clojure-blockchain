# syntax=docker/dockerfile:1

# ---- Build stage ----
# Leiningen image (bundles a JDK + Leiningen) to produce a standalone uberjar.
FROM clojure:temurin-21-lein-bookworm AS build

WORKDIR /build

# Copy the project definition first and pre-fetch dependencies, so this layer is
# cached and only re-run when project.clj changes.
COPY project.clj ./
RUN lein deps

# Copy the rest of the source and build the uberjar (a single fat jar containing
# the app, all dependencies, and Clojure itself).
COPY . .
RUN lein uberjar \
    && cp target/uberjar/*-standalone.jar /build/app.jar

# ---- Runtime stage ----
# Slim JRE only: the uberjar is self-contained, so no Leiningen or source needed.
FROM eclipse-temurin:21-jre-jammy AS runtime

# Run as a non-root user in production.
RUN useradd --system --create-home --shell /usr/sbin/nologin app
USER app
WORKDIR /home/app

COPY --from=build /build/app.jar /home/app/app.jar

# The server listens on port 4000 (hardcoded in core.clj).
EXPOSE 4000

ENTRYPOINT ["java", "-jar", "/home/app/app.jar"]
