#!/bin/sh
# Minimal Maven wrapper: downloads the Maven distribution named in
# .mvn/wrapper/maven-wrapper.properties from Maven Central and runs it.
set -eu

BASE_DIR=$(cd "$(dirname "$0")" && pwd)
PROPS="$BASE_DIR/.mvn/wrapper/maven-wrapper.properties"

URL=$(sed -n 's/^distributionUrl=//p' "$PROPS" | tr -d '\r')
[ -n "$URL" ] || { echo "mvnw: distributionUrl missing in $PROPS" >&2; exit 1; }

DIST_NAME=$(basename "$URL" .zip)
DIST_NAME=${DIST_NAME%-bin}
MAVEN_USER_HOME=${MAVEN_USER_HOME:-$HOME/.m2}
DIST_DIR="$MAVEN_USER_HOME/wrapper/dists/$DIST_NAME"
MVN_HOME="$DIST_DIR/$DIST_NAME"

if [ ! -x "$MVN_HOME/bin/mvn" ]; then
  mkdir -p "$DIST_DIR"
  TMP=$(mktemp -d "$DIST_DIR/tmp.XXXXXX")
  trap 'rm -rf "$TMP"' EXIT
  echo "mvnw: downloading $URL" >&2
  if command -v curl >/dev/null 2>&1; then
    curl -fsSL "$URL" -o "$TMP/dist.zip"
  elif command -v wget >/dev/null 2>&1; then
    wget -q "$URL" -O "$TMP/dist.zip"
  else
    echo "mvnw: neither curl nor wget found" >&2; exit 1
  fi
  SUM=$(sed -n 's/^distributionSha512Sum=//p' "$PROPS" | tr -d '\r')
  if [ -n "$SUM" ]; then
    if command -v sha512sum >/dev/null 2>&1; then ACTUAL=$(sha512sum "$TMP/dist.zip" | cut -d' ' -f1)
    else ACTUAL=$(shasum -a 512 "$TMP/dist.zip" | cut -d' ' -f1); fi
    [ "$ACTUAL" = "$SUM" ] || { echo "mvnw: checksum mismatch" >&2; exit 1; }
  fi
  unzip -q "$TMP/dist.zip" -d "$TMP/x"
  rm -rf "$MVN_HOME"
  mv "$TMP/x/$DIST_NAME" "$MVN_HOME"
  chmod +x "$MVN_HOME/bin/mvn"
fi

export MAVEN_PROJECTBASEDIR="$BASE_DIR"
exec "$MVN_HOME/bin/mvn" "$@"
