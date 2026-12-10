#!/usr/bin/env bash
set -euo pipefail
DESTINATION="${1:-build/native-dependencies}"
mkdir -p "$DESTINATION"
download(){ curl -fsSL --retry 8 --retry-all-errors --retry-delay 5 "$1" -o "$DESTINATION/$2"; }
download "https://repo.maven.apache.org/maven2/com/healthmarketscience/jackcess/jackcess/4.0.10/jackcess-4.0.10.jar" jackcess-4.0.10.jar
download "https://repo.maven.apache.org/maven2/org/apache/commons/commons-lang3/3.15.0/commons-lang3-3.15.0.jar" commons-lang3-3.15.0.jar
download "https://repo.maven.apache.org/maven2/commons-logging/commons-logging/1.2/commons-logging-1.2.jar" commons-logging-1.2.jar
