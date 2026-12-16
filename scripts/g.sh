#!/usr/bin/env bash
# Atalho local: roda o Gradle com o JDK do Android Studio e guarda a saída.
# Uso: scripts/g.sh <tarefas gradle...>
export JAVA_HOME="/c/Program Files/Android/Android Studio/jbr"
cd "$(dirname "$0")/.." || exit 1
mkdir -p .superpowers/logs
./gradlew --console=plain "$@" > .superpowers/logs/last.txt 2>&1
code=$?
grep -E "FAILED|BUILD (SUCCESSFUL|FAILED)|^e: |error:|tests completed|Test.*>.*(FAILED|PASSED)" .superpowers/logs/last.txt | head -60
exit $code
