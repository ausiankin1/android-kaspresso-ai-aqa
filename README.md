# Task & Expense Tracker — фреймворк мобильной автоматизации (Android)

Kotlin · **Kaspresso** (Espresso / UI Automator / Kakao) · **Allure** · **MockWebServer** · GitHub Actions · Python-инструменты для разбора падений

Самодостаточный проект: небольшое Android-приложение *Task & Expense Tracker* (`app/src/main`), UI-тестовый фреймворк к нему (`app/src/androidTest`), CI и два Python-инструмента.

## Готовые артефакты

Результаты работы инструментов, которые можно посмотреть без эмулятора:

| Артефакт | Что это |
|---|---|
| [`TRACEABILITY_MATRIX.md`](TRACEABILITY_MATRIX.md) | Ручные тест-кейсы ↔ 28 автотестов (`@TmsLink`), покрытие и пробелы. Генерируется `tools/test_model_sync.py` |
| [`SAMPLE_AI_FAILURE_REPORT.md`](SAMPLE_AI_FAILURE_REPORT.md) | Разбор примеров падений (дефект продукта, flaky-тест, проблема окружения) из `tools/ai_failure_analyzer.py` в офлайн-режиме эвристик |
| [`.github/workflows/android-tests.yml`](.github/workflows/android-tests.yml) | CI: эмулятор → Kaspresso → Allure → анализ падений → артефакты |

---

## 1. Структура репозитория

```
.
├── app/
│   ├── build.gradle.kts                 # AGP, Kaspresso, Allure, MockWebServer
│   └── src/
│       ├── main/                        # тестируемое приложение
│       │   └── java/com/qa/taskexpense/
│       │       ├── AppConfig.kt         # base URL (тесты направляют его на MockWebServer), таймауты
│       │       ├── data/                # Repository, Validators, ApiClient, модели
│       │       └── ui/                  # MainActivity, ExpenseActivity, TaskAdapter
│       ├── debug/AndroidManifest.xml    # HTTP для MockWebServer и хранилище для Allure
│       └── androidTest/java/com/qa/taskexpense/
│           ├── framework/               # QaTestRunner, BaseUiTest, MockServerRule,
│           │                            #   AllureFailureWatcher, DeviceUtils
│           ├── screens/                 # AppScreen (база), MainScreen, ExpenseScreen
│           └── tests/                   # TaskFlow, ExpenseFlow, NegativeBoundary, Permission,
│                                        #   Lifecycle, Network, KnownIssues
├── tools/
│   ├── ai_failure_analyzer.py           # разбор первопричин (OpenAI-совместимый API или Ollama)
│   ├── test_model_sync.py               # матрица @TmsLink ↔ ручные кейсы
│   ├── requirements.txt
│   └── samples/allure-results/          # фикстуры, чтобы запустить анализатор без Android
├── test-model/manual_cases.csv          # «выгрузка из TMS» ручных кейсов
├── scripts/ci-run-tests.sh              # прогон на подключённом эмуляторе и сбор артефактов
└── .github/workflows/android-tests.yml
```

## 2. Архитектура

```
            ┌──────────────────────── Слой тестов (tests/) ─────────────────────────┐
            │  @Epic/@Feature/@Story/@TmsLink/@Severity  ·  Kaspresso run { step {} } │
            └───────────────┬───────────────────────────────────────┬───────────────┘
                            │ говорящие вызовы                      │ правила
                  ┌─────────▼─────────┐                   ┌─────────▼──────────────────┐
                  │ Screen Objects    │                   │ framework/                  │
                  │ AppScreen<T>      │                   │  BaseUiTest (RuleChain)     │
                  │  ├ MainScreen     │                   │  MockServerRule             │
                  │  └ ExpenseScreen  │                   │  AllureFailureWatcher       │
                  │ Kakao + шаги      │                   │  DeviceUtils (UiAutomator)  │
                  │ Allure            │                   │  QaTestRunner               │
                  └─────────┬─────────┘                   └─────────┬──────────────────┘
                            └───────────► Тестируемое приложение ◄──┘
                                   (ApiClient → MockWebServer на устройстве)
```

**Правила Screen Object**

* Тесты не обращаются к Kakao-элементам напрямую — только к методам вроде `MainScreen.addTask("x")`.
* `AppScreen<T>` (абстрактный наследник `KScreen<T>`) даёт общий хелпер Allure-шагов. `MainScreen` и `ExpenseScreen` — объекты с приватными локаторами и публичными действиями и проверками. `TaskItem` описывает строку списка (`KRecyclerItem`).
* Ожидаемые значения всегда передаёт тест: экран знает, *как* проверить, тест — *что* ожидать.
* `BaseUiTest` собирает всё вместе: Kaspresso с flaky-safe повторами (8 с / 250 мс) и `RuleChain`
  `ResetStateRule → MockServerRule → ActivityScenarioRule → AllureFailureWatcher`. Перехватчик падений **самый внутренний**, чтобы скриншот снимался, пока упавший экран ещё виден.

**Изоляция.** Android Test Orchestrator не используется: перезапуск процесса на каждый тест подвешивал медленные эмуляторы в CI. Все тесты идут в одном процессе, `ResetStateRule` сбрасывает состояние приложения и ориентацию. Выданные разрешения сохраняются в пределах установки, поэтому в `PermissionTest` тест на *отказ* всегда идёт перед тестом на *выдачу* (`@FixMethodOrder`). Запускать на чистой установке/AVD.

### Набор тестов (28)

| Область | Класс | Что проверяется |
|---|---|---|
| Позитивные сценарии | `TaskFlowTest`, `ExpenseFlowTest` | добавление, переключение и удаление задач, расходы и итоги |
| Негативные и граничные | `NegativeBoundaryTest` | пустое название, 50/51 символ, суммы: пусто / 0 / `1000000.00` / `1000000.01` / 3 знака |
| Разрешения | `PermissionTest` | камера и геолокация: выдача и отказ через `device.permissions` |
| Поворот и фон | `LifecycleTest` | поворот списка, поворот формы с несохранённым вводом, HOME → возврат |
| Сетевые ошибки | `NetworkTest` + `MockServerRule` | 200, HTTP 503, таймаут чтения, битый JSON, обрыв соединения |
| Демонстрация падений | `KnownIssuesTest` | см. ниже |

### Намеренные падения

| Тест | Тип | Причина |
|---|---|---|
| `ExpenseFlowTest.addDecimalExpenses_totalIsExact` (TC-202) | **Падает — дефект продукта** | `Repository.totalExpenses()` обрезает суммы через `toInt()`: `10.99 + 5.50` даёт `$15.00` вместо `$16.49` (`BUG-4711`) |
| `KnownIssuesTest.tipBanner_visibleAfterFixedSleep_isFlaky` (TC-701) | **Flaky** | Баннер появляется через случайные 300–1200 мс, а тест делает `Thread.sleep(700)` и проверяет без повторов. Стабильный двойник `tipBanner_appearsEventually` (TC-702) показывает, как исправить |

## 3. Интеграция с Allure

* `QaTestRunner` наследует `AllureAndroidJUnitRunner`: каждый JUnit-тест становится результатом Allure в `/sdcard/allure-results`.
* Аннотации: `@Epic`, `@Feature` (на классе), `@Story`, `@TmsLink`, `@Severity`, `@Description`, `@Issue` (на методе).
* **Шаги.** Методы экранов помечены `@Step` **и** оборачивают тело в `Allure.step(name) { … }`. На Android аннотация не вплетается (для этого нужен AspectJ, только JVM), поэтому шаги в отчёте создаёт явный вызов.
* **При падении** `AllureFailureWatcher` прикладывает **скриншот** и **дамп logcat** (`logcat -d -v threadtime -t 2000` от имени shell, поэтому видны и системные буферы). CI дополнительно сохраняет полный logcat прогона.
* При желании поверх можно подключить `kaspresso-allure-support` (`withForcedAllureSupport()`): он превращает шаги Kaspresso в шаги Allure и добавляет видео и дампы иерархии View.

## 4. Локальный запуск

Нужно: JDK 17, Android SDK (platform 34), эмулятор или устройство, Python 3.9+, Node 18+ или Allure CLI.

```bash
# один раз: сгенерировать Gradle wrapper (бинарный jar не коммитится)
gradle wrapper --gradle-version 8.5

# запустить эмулятор (рекомендуется API 29), затем:
./gradlew connectedAndroidTest                       # весь набор
./gradlew connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=com.qa.taskexpense.tests.NetworkTest   # один класс
```

На **API 30+** один раз после установки приложения выдайте Allure доступ к хранилищу (`scripts/ci-run-tests.sh` делает это сам):

```bash
adb shell appops set --uid com.qa.taskexpense MANAGE_EXTERNAL_STORAGE allow
```

### Просмотр отчёта Allure

```bash
adb pull /sdcard/allure-results ./allure-results
npm install --global allure-commandline        # или: brew install allure
allure serve allure-results                    # временный локальный сервер
allure generate allure-results --clean -o allure-report && allure open allure-report
```

В CI отчёт лежит в артефакте **`allure-report`**, а сырые результаты, logcat, анализ падений и матрица — в **`test-artifacts`**. Собственные отчёты Gradle: `app/build/reports/androidTests/connected`.

## 5. CI/CD (`.github/workflows/android-tests.yml`)

1. Checkout, JDK 17, Gradle 8.5 (wrapper генерируется, если его нет), включение KVM.
2. `reactivecircus/android-emulator-runner` (API 29, x86_64, headless) запускает `scripts/ci-run-tests.sh`: прогон тестов, **сохранение кода возврата вместо падения шага**, выгрузка `allure-results` и logcat.
3. `tools/test_model_sync.py` пишет матрицу трассируемости в summary.
4. **Если код возврата ≠ 0**, `tools/ai_failure_analyzer.py` добавляет вердикты в summary. По умолчанию только эвристики; для LLM задайте секрет `LLM_API_KEY` (опционально `LLM_BASE_URL` и переменную `LLM_MODEL`).
5. Генерируется HTML-отчёт Allure, отчёт и артефакты загружаются всегда.
6. Gate роняет job, если не создано ни одного результата теста (сломана сборка или прогон). Падения самих тестов допускаются при `ALLOW_KNOWN_FAILURES: "true"` (значение по умолчанию из-за намеренных падений). Для настоящего quality gate поставьте `"false"`.

Ручной запуск (`workflow_dispatch`) принимает параметр `test_class`.

## 6. Анализатор падений (`tools/ai_failure_analyzer.py`)

```
Allure JSON / Allure XML / JUnit XML ─┐
logcat (вложение или --logcat) ───────┼─► сжатие ─► маскирование секретов ─► эвристики ─► LLM ─► JSON + Markdown
история ретраев ──────────────────────┘                                        └── офлайн-fallback ──┘
```

* **Вход.** `*-result.json` (основной: сообщение, стектрейс, путь упавшего шага, TMS-ссылка, метки, ретраи), старый Allure XML и JUnit `TEST-*.xml`. Из logcat остаются стеки `FATAL EXCEPTION`, ANR и строки ошибок приложения.
* **Приватность.** Bearer-токены, `api_key/token/password=…`, ключи `sk-…`/`AIza…` и e-mail маскируются до отправки. `--dry-run` показывает промпты; с Ollama данные не покидают машину.
* **Вердикт:** `PRODUCT_BUG | FLAKY_TEST | ENVIRONMENT_ISSUE | TEST_CODE_ISSUE | UNKNOWN`, а также `confidence`, `root_cause`, `evidence[]`, `suggested_fix`, `fix_target` (`app|test|infra`). Эвристический вердикт считается всегда, передаётся LLM как подсказка и сохраняется рядом для аудита. Если LLM недоступна или вернула не JSON, используется эвристика с пометкой об этом.
* **Сигналы эвристик:** прошёл при ретрае → flaky; фиксированные паузы → flaky; `DeadObjectException`, `INSTALL_FAILED`, `UnknownHostException` → окружение; фреймы приложения в `FATAL EXCEPTION` → дефект продукта; расхождение ожидаемого и фактического → дефект продукта.

```bash
pip install -r requirements.txt

# 1) демо на фикстурах без LLM и зависимостей
python tools/ai_failure_analyzer.py --results-dir tools/samples/allure-results --provider heuristic

# 2) бесплатно и локально через Ollama
ollama pull llama3.1
python tools/ai_failure_analyzer.py --results-dir allure-results --logcat build/ci/logcat-full.txt \
       --provider ollama --model llama3.1

# 3) любой OpenAI-совместимый endpoint
export LLM_API_KEY=sk-...
python tools/ai_failure_analyzer.py --provider openai --model gpt-4o-mini --base-url https://api.openai.com/v1
```

`--provider auto` (по умолчанию) выбирает OpenAI-совместимый API при наличии ключа, иначе локальный Ollama, иначе эвристики. `--fail-on PRODUCT_BUG` возвращает код `2` при таком вердикте, `--max-tests` ограничивает расходы.

Ответ модели — это подсказка для триажа, а не истина: перед заведением дефекта смотрите скриншот и logcat в Allure.

## 7. Матрица трассируемости (`tools/test_model_sync.py`)

Разбирает все `@Test` в `app/src/androidTest` с аннотациями `@TmsLink`, `@Epic/@Feature/@Story/@Severity/@Issue` (аннотации класса наследуются) и сопоставляет с `test-model/manual_cases.csv` (`id,title,area,priority,automation`). Опционально добавляет статус последнего прогона из Allure.

```bash
python tools/test_model_sync.py                                   # → reports/traceability-matrix.{md,json}
python tools/test_model_sync.py --results-dir allure-results \
       --tms-url "https://tms.example.com/case/{id}"              # + статусы и кликабельные id
python tools/test_model_sync.py --check --min-coverage 85         # CI-гейт
```

Для каждого кейса показывается: автоматизирован, пробел (например, TC-309, TC-504, TC-606) или только вручную; отдельно — тесты без `@TmsLink`, ссылки на несуществующие id и дубли. CSV можно заменить выгрузкой из TestRail / Xray / Allure TestOps.

## 8. Ограничения

* Версии: AGP 8.2.2, Kotlin 1.9.22, Gradle 8.5, Kaspresso 1.5.5, allure-kotlin 2.4.0, MockWebServer 4.12.0.
* allure-kotlin пишет в общее хранилище: на API ≤ 29 это работает сразу, на API 30+ нужна команда `appops` выше.
* Диалоги разрешений различаются между версиями Android и прошивками; CI использует API 29. Камера и GPS только запрашиваются, железо не задействуется.
* Частота падения flaky-теста зависит от скорости эмулятора — он недетерминирован намеренно.
