#!/usr/bin/env bash
# Construit LanterneMC puis crée une application autonome (Java embarqué) dans dist/
set -euo pipefail
cd "$(dirname "$0")/.."

mvn -B -q package

case "$(uname -s)" in
  Darwin) ICON=packaging/icon.icns ;;
  *)      ICON=packaging/icon.png ;;
esac

rm -rf dist
jpackage \
  --type app-image \
  --name LanterneMC \
  --app-version 1.0.0 \
  --vendor "LanterneMC" \
  --input target/app \
  --main-jar LanterneMC.jar \
  --main-class fr.lanternemc.LanterneMC \
  --icon "$ICON" \
  --dest dist \
  --add-modules java.desktop,java.logging,java.net.http,jdk.crypto.ec,java.management,jdk.management,jdk.unsupported \
  --jlink-options "--strip-debug --no-man-pages --no-header-files"

echo "Application créée dans dist/"