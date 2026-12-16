#!/bin/sh
set -eu

PROJECT_DIR=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
PROPERTIES="$PROJECT_DIR/.mvn/wrapper/maven-wrapper.properties"
MAVEN_URL=$(sed -n 's/^distributionUrl=//p' "$PROPERTIES")
if [ -z "$MAVEN_URL" ]; then
    printf '%s\n' 'Maven distributionUrl is missing from .mvn/wrapper/maven-wrapper.properties' >&2
    exit 1
fi

MAVEN_ARCHIVE=${MAVEN_URL##*/}
MAVEN_VERSION=${MAVEN_ARCHIVE#apache-maven-}
MAVEN_VERSION=${MAVEN_VERSION%-bin.zip}
MAVEN_USER_HOME=${MAVEN_USER_HOME:-"${HOME:?HOME must be set}/.m2"}
MAVEN_CACHE=$MAVEN_USER_HOME/wrapper/dists/apache-maven-$MAVEN_VERSION
MAVEN_HOME=$MAVEN_CACHE/apache-maven-$MAVEN_VERSION

if [ ! -x "$MAVEN_HOME/bin/mvn" ]; then
    mkdir -p "$MAVEN_CACHE"
    printf 'Downloading Maven %s...\n' "$MAVEN_VERSION"
    if command -v curl >/dev/null 2>&1; then
        curl -fsSL "$MAVEN_URL" -o "$MAVEN_CACHE/maven.zip"
    elif command -v wget >/dev/null 2>&1; then
        wget -q "$MAVEN_URL" -O "$MAVEN_CACHE/maven.zip"
    else
        printf '%s\n' 'Maven Wrapper requires curl or wget to download Maven.' >&2
        exit 1
    fi
    unzip -q -o "$MAVEN_CACHE/maven.zip" -d "$MAVEN_CACHE"
    rm "$MAVEN_CACHE/maven.zip"
fi

if [ ! -x "$MAVEN_HOME/bin/mvn" ]; then
    printf '%s\n' 'Maven distribution was not extracted correctly.' >&2
    exit 1
fi
exec "$MAVEN_HOME/bin/mvn" -f "$PROJECT_DIR/pom.xml" "$@"