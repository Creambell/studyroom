#!/usr/bin/env sh
set -eu
cd "$(dirname "$0")"
if ! command -v java >/dev/null 2>&1; then
    echo "Java 17 or newer is required."
    exit 1
fi
if [ ! -f build/libs/studyroom.jar ]; then
    sh ./gradlew bootJar
fi
echo "Open http://localhost:${PORT:-8080} after startup. Press Ctrl+C to stop."
exec java -jar build/libs/studyroom.jar

