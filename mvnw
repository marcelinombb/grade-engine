#!/bin/bash
export JAVA_HOME="/usr/lib/jvm/java-21-openjdk-amd64"
exec /tmp/apache-maven-3.9.9/bin/mvn "$@"
