#!/bin/sh
set -eu

PROJECT_DIR=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
cd "$PROJECT_DIR"
./mvnw -q package
exec java -cp "$PROJECT_DIR/target/classes" racing.app.Main "$@"