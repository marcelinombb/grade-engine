#!/bin/bash
if [ -d "/usr/lib/jvm/java-21-openjdk-amd64" ]; then
  export JAVA_HOME="/usr/lib/jvm/java-21-openjdk-amd64"
fi
if command -v mvn >/dev/null 2>&1; then
  exec mvn "$@"
elif [ -x "$HOME/.local/bin/mvn" ]; then
  exec "$HOME/.local/bin/mvn" "$@"
else
  exec /tmp/apache-maven-3.9.9/bin/mvn "$@"
fi
