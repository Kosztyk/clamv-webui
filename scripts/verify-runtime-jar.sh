#!/bin/sh
# Execute from a clean source tree after packaging, with a JDK on PATH.
set -eu
[ "$#" -eq 1 ] && [ -f "$1" ] || { echo "Expected exactly one application JAR" >&2; exit 1; }
scratch=$(mktemp -d)
trap 'rm -rf "$scratch"' EXIT
jar tf "$1" > "$scratch/contents"
retired='(^|/)(jquery-3\.6\.0\.min\.js|NativeClamdtopWebSocketHandler(\$[^/]*)?\.class)$'
if grep -E "$retired" "$scratch/contents" > "$scratch/retired"; then
    echo 'Retired JavaScript or ClamdTop bytecode in application JAR:' >&2
    cat "$scratch/retired" >&2
    exit 1
else
    status=$?
    [ "$status" -eq 1 ] || exit "$status"
fi
# Compare the actual Spring Boot tree to the clean compiler/resource output.
# Boot relocates META-INF entries outside BOOT-INF/classes.
export LC_ALL=C
sed -n 's|^BOOT-INF/classes/||p' "$scratch/contents" | sed '/^$/d; /\/$/d' | sort > "$scratch/actual"
(cd target/classes && find . -type f ! -path './META-INF/*' -print) > "$scratch/files"
sed 's|^\./||' "$scratch/files" | sort > "$scratch/expected"
test -s "$scratch/actual"
diff -u "$scratch/expected" "$scratch/actual"
grep -Fxq 'static/js/jquery-3.7.1.min.js' "$scratch/actual"
grep -Fxq 'info/trizub/clamav/webclient/web/NativeClamdtopWebSocket.class' "$scratch/actual"
echo 'Verified packaged classes and resources'
