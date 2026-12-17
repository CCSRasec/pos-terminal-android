#!/usr/bin/env bash
# Pipeline completa: lint, testes de todos os módulos e flavors, e APKs debug.
# Roda igual na máquina e no GitHub Actions. Uso: scripts/ci.sh [--skip-build]
set -euo pipefail
cd "$(dirname "$0")/.."

# AGP 8.13 precisa de JDK 17+. Usa o JAVA_HOME do ambiente quando já aponta para um JDK
# compatível (CI, SDKMAN...); senão, tenta o JBR do Android Studio no macOS.
java_major() {
  "$1/bin/java" -version 2>&1 | awk -F'"' '/version/ { split($2, v, "."); print v[1]; exit }'
}
if [[ -z "${JAVA_HOME:-}" || ! -x "${JAVA_HOME}/bin/java" || "$(java_major "$JAVA_HOME")" -lt 17 ]]; then
  STUDIO_JBR="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
  if [[ -x "$STUDIO_JBR/bin/java" ]]; then
    export JAVA_HOME="$STUDIO_JBR"
  else
    echo "Defina JAVA_HOME para um JDK 17 ou superior." >&2
    exit 1
  fi
fi
echo "==> JDK: $JAVA_HOME ($(java_major "$JAVA_HOME"))"

GRADLE=(./gradlew --console=plain)

echo "==> Formatação (ktlint)"
"${GRADLE[@]}" ktlintCheck

echo "==> Android Lint (warnings contam como erro)"
# Uma variante por vez: em paralelo, a análise de uma lê fontes geradas pelo Hilt da outra.
"${GRADLE[@]}" :app:lintAcmepayDebug
"${GRADLE[@]}" :app:lintSandboxDebug

echo "==> Testes unitários (domínio, dados, adquirentes e app nos dois flavors)"
"${GRADLE[@]}" \
  :core:domain:test \
  :core:data:testDebugUnitTest \
  :acquirer:acmepay:testDebugUnitTest \
  :acquirer:sandbox:testDebugUnitTest \
  :app:testAcmepayDebugUnitTest \
  :app:testSandboxDebugUnitTest

if [[ "${1:-}" != "--skip-build" ]]; then
  echo "==> APKs debug"
  "${GRADLE[@]}" :app:assembleAcmepayDebug :app:assembleSandboxDebug
  echo "APKs em app/build/outputs/apk/"
fi
