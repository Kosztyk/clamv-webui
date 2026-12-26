#!/bin/sh
# Prepare an owner-only Tomcat multipart spool inside the same mounted data volume.
# Never run as root; preserve UID 10001, private uploads and issue #15 isolation.
set -eu
umask 077
# HotSpot prints the contents of these variables before Logback can redact them.
# Move a legacy JSSE password into the application's existing private setting.
# Parse JVM quoting without evaluating any shell syntax or putting values in argv.
sanitize_jvm_options() {
    parsed=$(awk -v key="$1" '
        function emit() {
            if (index(token, prefix) == 1) {
                if (++matches != 1) exit 1
                password = substr(token, length(prefix) + 1)
            } else if (raw != "") {
                clean = clean (clean == "" ? "" : " ") raw
            }
            token = raw = ""
        }
        BEGIN {
            prefix = "-Djavax.net.ssl.trustStorePassword="
            s = ENVIRON[key]
            if (s ~ /[\r\n]/) exit 1
            for (i = 1; i <= length(s); ++i) {
                ch = substr(s, i, 1)
                if (quote == "" && ch ~ /[[:space:]]/) { emit(); continue }
                raw = raw ch
                if (quote != "" && ch == quote) quote = ""
                else if (quote == "" && (ch == "\"" || ch == "\047")) quote = ch
                else token = token ch
            }
            if (quote != "") exit 1
            emit()
            if (matches != 1 || password == "" || index(clean, "trustStorePassword")) exit 1
            print clean
            print password
        }') || {
        echo 'Invalid or ambiguous JVM truststore option. Use the private truststore setting.' >&2
        exit 1
    }
    clean_options=${parsed%%"$newline"*}
    extracted=${parsed#*"$newline"}
    if [ -n "${CLAMAV_TRUSTSTORE_PASSWORD:-}" ] && [ "$CLAMAV_TRUSTSTORE_PASSWORD" != "$extracted" ]; then
        echo 'Conflicting truststore password sources.' >&2
        exit 1
    fi
    CLAMAV_TRUSTSTORE_PASSWORD=$extracted
    export CLAMAV_TRUSTSTORE_PASSWORD
    if [ -n "$clean_options" ]; then
        export "$1=$clean_options"
    else
        unset "$1"
    fi
    unset parsed extracted clean_options
}
newline='
'
case ${JAVA_TOOL_OPTIONS:-} in *trustStorePassword*) sanitize_jvm_options JAVA_TOOL_OPTIONS ;; esac
case ${JDK_JAVA_OPTIONS:-} in *trustStorePassword*) sanitize_jvm_options JDK_JAVA_OPTIONS ;; esac
case ${_JAVA_OPTIONS:-} in *trustStorePassword*) sanitize_jvm_options _JAVA_OPTIONS ;; esac

# Prepare the default on-volume spool. A custom Configuration Center location must
# already exist and be owner-only; the GUI verifies this before saving.
# An explicit deployment override is still supported and takes precedence.
location="${SPRING_SERVLET_MULTIPART_LOCATION:-${CLAMAV_CONTAINER_MULTIPART_DEFAULT:-}}"
if [ -n "$location" ]; then
    case "$location" in
        /*) ;;
        *) echo 'Multipart spool default/override must be absolute' >&2; exit 1 ;;
    esac
    # Do not follow a user-supplied symlink for the temporary storage directory.
    [ ! -L "$location" ] || { echo 'Multipart temp directory must not be a symlink' >&2; exit 1; }
    if [ "$location" = /app/data/tmp/multipart ]; then
        [ ! -L /app/data ] && [ ! -L /app/data/tmp ] || {
            echo 'Multipart temp parent must not be a symlink' >&2; exit 1;
        }
    fi
    mkdir -p -- "$location"
    chmod 0700 -- "$location"
fi
# Container-aware heap, leaving headroom for native libraries, threads and multipart IO.
# Set JAVA_TOOL_OPTIONS for additional JVM flags; override percent if required.
exec java -XX:MaxRAMPercentage="${JAVA_MAX_RAM_PERCENTAGE:-70.0}" -XX:+ExitOnOutOfMemoryError -jar /app/clamav-web-client.jar "$@"
