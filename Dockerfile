# The pinned JDK 25 LTS builder targets the Java 21 runtime.
# Keep the tag for human readability; update both digests through Dependabot.
FROM maven:3.10.2-eclipse-temurin-25-noble@sha256:db9554e1ea4a75d085d4bd2b66ea3d637cdf71c964823a1302d18b21bd60a558 AS build
WORKDIR /src
COPY pom.xml ./
COPY scripts/docker-maven-dependencies.sh /tmp/docker-maven-dependencies.sh
RUN sh /tmp/docker-maven-dependencies.sh
COPY src ./src
# Older checkouts can retain deleted inputs when an update is unpacked in place.
# Filter only the builder's copy, even when the host missed .dockerignore.
RUN find src/main \( -type f -o -type l \) \( \
        -name 'jquery-3.6.0.min.js' -o \
        -name 'NativeClamdtopWebSocketHandler.java' -o \
        -name 'NativeClamdtopWebSocketHandler.class' -o \
        -name 'NativeClamdtopWebSocketHandler$*.class' \
    \) -print -delete && \
    test -s src/main/resources/static/js/jquery-3.7.1.min.js && \
    test -s src/main/java/info/trizub/clamav/webclient/web/NativeClamdtopWebSocket.java
COPY dashboards ./dashboards
COPY DOCUMENTATION.md ./
COPY scripts/verify-runtime-jar.sh /tmp/verify-runtime-jar.sh
RUN mvn -B -q clean verify && sh /tmp/verify-runtime-jar.sh target/clamav-web-client*.jar

# Build the patched runtime packages and native ClamdTop against the same ABI.
FROM eclipse-temurin:21-jre-alpine-3.24@sha256:ac05c3c42b7c2f1a52c9bd52f01041fa1958231b15ebeae7420429cbc5baf474 AS clamdtop-extract
WORKDIR /tmp/native
# Use signed packages from the runtime's own Alpine stable branch in both stages.
RUN apk add --no-cache --upgrade abuild build-base 'openssl>=3.5.10-r0' 'openssl-dev>=3.5.10-r0' 'libcrypto3>=3.5.10-r0' 'libssl3>=3.5.10-r0'
COPY docker/ ./
RUN set -eux; \
    SUDO='' abuild-keygen -a -i -n; \
    apk update; \
    arch="$(apk --print-arch)"; \
    packages="/tmp/release-apks/native/$arch"; \
    for package in libmspack libxml2 libfontenc fontconfig clamav; do \
        echo "Building $package"; \
        if ! abuild -F -r -C "$package" -P /tmp/release-apks > /tmp/native-package.log 2>&1; then \
            tail -n 100 /tmp/native-package.log >&2; \
            exit 1; \
        fi; \
        tail -n 12 /tmp/native-package.log; \
    done; \
    rm -f /tmp/native-package.log; \
    mkdir /runtime-apks; \
    cp "$packages/libmspack-0.12_alpha-r0.apk" \
       "$packages/libxml2-2.15.4-r0.apk" "$packages/libxml2-16-2.15.4-r0.apk" \
       "$packages/libfontenc-1.1.10-r0.apk" "$packages/fontconfig-2.17.1-r2.apk" \
       "$packages/clamav-libs-1.4.7-r0.apk" /runtime-apks/; \
    cp -a /etc/apk/keys /runtime-apks/keys; \
    apk add --no-cache /runtime-apks/*.apk "$packages/clamav-1.4.7-r0.apk"; \
    test -x /usr/bin/clamdtop

FROM eclipse-temurin:21-jre-alpine-3.24@sha256:ac05c3c42b7c2f1a52c9bd52f01041fa1958231b15ebeae7420429cbc5baf474 AS runtime-rootfs
WORKDIR /app
COPY --from=clamdtop-extract --chown=0:0 --chmod=0555 /usr/bin/clamdtop /usr/bin/clamdtop
COPY --chown=0:0 --chmod=0444 licenses/clamav-COPYING.txt /usr/share/doc/clamav/COPYING.txt
RUN --mount=type=bind,from=clamdtop-extract,source=/runtime-apks,target=/runtime-apks \
    set -eux; \
    apk --keys-dir /runtime-apks/keys add --no-cache /runtime-apks/*.apk; \
    apk add --no-cache --upgrade 'openssl>=3.5.10-r0' 'libcrypto3>=3.5.10-r0' 'libssl3>=3.5.10-r0' \
        busybox musl curl ncurses-terminfo 'so:libncursesw.so.6' util-linux-misc; \
    apk del gnupg coreutils

# Temurin supplies the Java 21 JRE on 3.24. Switch the entire runtime to the
# next stable branch after the signed local APKs are installed. Keep their
# checksum constraints in /etc/apk/world. Never combine stable and edge.
RUN set -eux; \
    test "$(cut -d. -f1,2 /etc/alpine-release)" = 3.24; \
    printf '%s\n' https://dl-cdn.alpinelinux.org/alpine/v3.25/main \
        https://dl-cdn.alpinelinux.org/alpine/v3.25/community > /etc/apk/repositories; \
    apk --no-cache upgrade --no-self-upgrade; \
    test "$(cut -d. -f1,2 /etc/alpine-release)" = 3.25; \
    rm -f /var/cache/apk/APKINDEX.* /etc/group.apk-new /etc/passwd.apk-new /etc/shadow.apk-new; \
    chmod 0755 /usr/share/doc /usr/share/doc/clamav; \
    apk -v info -e 'openssl>=3.5.10-r0' 'libcrypto3>=3.5.10-r0' 'libssl3>=3.5.10-r0' \
        'busybox>=1.38.0-r13' 'busybox-binsh>=1.38.0-r13' 'ssl_client>=1.38.0-r13' \
        'curl>=8.24.0-r0' 'libcurl>=8.24.0-r0' 'musl>=1.2.6-r7' 'musl-utils>=1.2.6-r7' \
        'libxml2>=2.15.4-r0' 'libxml2-16>=2.15.4-r0' 'libmspack>=0.12_alpha-r0' \
        'libfontenc>=1.1.10-r0' 'clamav-libs>=1.4.7-r0'; \
    test ! -e /usr/lib/libexpat.so.1; \
    test -e /usr/lib/libxml2.so.16; \
    test ! -e /usr/lib/libxml2.so.2; \
    java -version; \
    curl --version; \
    /usr/bin/clamdtop --version; \
    test -x /usr/bin/script; \
    test ! -e /usr/sbin/clamd; \
    test ! -e /usr/bin/freshclam; \
    ! apk info -e clamav >/dev/null 2>&1

# Fixed numeric IDs work with Kubernetes runAsNonRoot admission checks.
RUN addgroup -g 10001 clamav-web && \
    adduser -D -u 10001 -G clamav-web -s /bin/sh clamav-web && \
    install -d -o 10001 -g 10001 -m 0755 /app/data && \
    install -d -o 10001 -g 10001 -m 0700 /app/conf

# Copy the updated filesystem, including Alpine's installed-package database.
FROM scratch
COPY --from=runtime-rootfs / /
ENV JAVA_HOME=/opt/java/openjdk \
    PATH=/opt/java/openjdk/bin:/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin \
    LANG=en_US.UTF-8 LANGUAGE=en_US:en LC_ALL=en_US.UTF-8
ARG CLAMAV_APP_VERSION=2.1.1-beta.4
LABEL org.opencontainers.image.version=$CLAMAV_APP_VERSION
WORKDIR /app

COPY --from=build --chown=0:0 --chmod=0444 /src/target/clamav-web-client*.jar /app/clamav-web-client.jar
# Multipart spool shares filesystem with /app/data/uploads; no cross-device copy.
ENV CLAMAV_CONTAINER_MULTIPART_DEFAULT=/app/data/tmp/multipart
COPY --chown=0:0 --chmod=0555 docker-entrypoint.sh /app/docker-entrypoint.sh
COPY --chown=0:0 --chmod=0555 scripts/issue37-healthcheck.sh /app/healthcheck.sh

USER 10001:10001
EXPOSE 8080
# Only Spring's minimal liveness response is anonymous; readiness/metrics remain protected.
HEALTHCHECK --interval=30s --timeout=6s --start-period=90s --retries=3 CMD ["/app/healthcheck.sh"]
ENTRYPOINT ["/app/docker-entrypoint.sh"]
