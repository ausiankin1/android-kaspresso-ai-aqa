#!/usr/bin/env bash
# Прогоняет инструментальные тесты на *подключённом* устройстве/эмуляторе и собирает артефакты.
# Сам не падает: код возврата Gradle пишется в build/ci/test-exit-code, чтобы следующие шаги
# (AI-анализ, генерация отчёта, загрузка) выполнялись всегда.
#
# Запуск: scripts/ci-run-tests.sh [доп. аргументы gradle, напр. -Pandroid.testInstrumentationRunnerArguments.class=...]
set -uo pipefail

PKG="com.qa.taskexpense"
OUT="build/ci"
GRADLE="./gradlew"
[ -x "$GRADLE" ] || GRADLE="gradle"   # wrapper ещё не сгенерирован -> берём установленный Gradle

mkdir -p "$OUT"
rm -rf "$OUT/allure-results"

adb wait-for-device
# API 30+ (scoped storage): разрешаем allure-kotlin писать в /sdcard/allure-results (на старых API безвредно).
adb shell appops set --uid "$PKG" MANAGE_EXTERNAL_STORAGE allow >/dev/null 2>&1 || true
adb shell rm -rf /sdcard/allure-results
adb logcat -c

"$GRADLE" connectedDebugAndroidTest --stacktrace "$@"
echo $? > "$OUT/test-exit-code"

adb logcat -d -v threadtime > "$OUT/logcat-full.txt" || true
adb pull /sdcard/allure-results "$OUT/allure-results" || mkdir -p "$OUT/allure-results"
echo "Collected $(find "$OUT/allure-results" -name '*-result.json' | wc -l | tr -d ' ') Allure result(s); gradle exit code $(cat "$OUT/test-exit-code")"
exit 0
