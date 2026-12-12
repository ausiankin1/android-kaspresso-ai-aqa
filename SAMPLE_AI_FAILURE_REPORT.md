> **Пример отчёта.** Сформирован `tools/ai_failure_analyzer.py --provider heuristic` по фикстурам из `tools/samples/allure-results`
> (дефект продукта, flaky-тест, проблема окружения) офлайн-классификатором на эвристиках. С `LLM_API_KEY` или локальным Ollama
> тот же отчёт содержит вердикты LLM с более подробным описанием первопричины. Перегенерировать:
> `python tools/ai_failure_analyzer.py --results-dir tools/samples/allure-results --provider heuristic`

# 🤖 AI-анализ упавших тестов

_2026-12-12T21:18:47+00:00 · провайдер `heuristic` · модель `-` · падений: 3_

| Класс | Кол-во |
|---|---|
| 🐞 PRODUCT_BUG | 1 |
| 🎲 FLAKY_TEST | 1 |
| 🏗️ ENVIRONMENT_ISSUE | 1 |

## 🐞 addDecimalExpenses_totalIsExact

- **Вердикт:** `PRODUCT_BUG` (уверенность 60%, источник: heuristic)
- **Тест:** `com.qa.taskexpense.tests.ExpenseFlowTest.addDecimalExpenses_totalIsExact` · TMS: TC-202
- **Первопричина:** Функциональная проверка упала с детерминированным расхождением ожидаемого и фактического: поведение приложения отличается от требований.
- **Как исправить (app):** Сравните фактическое и ожидаемое значения, найдите формирующий их код и исправьте логику.
- **Упавший шаг:** Total is 16.49 > Expense total reads "Total: $16.49"
- **Доказательства:**
  - java.lang.AssertionError: Expected: view has text "Total: $16.49" but: was "Total: $15.00"

<details><summary>Сообщение об ошибке</summary>

```
java.lang.AssertionError: Expected: view has text "Total: $16.49" but: was "Total: $15.00"
```
</details>

## 🎲 tipBanner_visibleAfterFixedSleep_isFlaky

- **Вердикт:** `FLAKY_TEST` (уверенность 60%, источник: heuristic)
- **Тест:** `com.qa.taskexpense.tests.KnownIssuesTest.tipBanner_visibleAfterFixedSleep_isFlaky` · TMS: TC-701
- **Первопричина:** Тест полагается на фиксированную паузу: результат проверки зависит от таймингов.
- **Как исправить (test):** Используйте flaky-safe проверки Kaspresso вместо sleep.
- **Доказательства:**
  - фиксированная пауза в шагах, сообщении или стеке

<details><summary>Сообщение об ошибке</summary>

```
java.lang.AssertionError: Tip banner should be visible after 700 ms
```
</details>

## 🏗️ sync_success_importsRemoteTasks

- **Вердикт:** `ENVIRONMENT_ISSUE` (уверенность 70%, источник: heuristic)
- **Тест:** `com.qa.taskexpense.tests.NetworkTest.sync_success_importsRemoteTasks` · TMS: TC-601
- **Первопричина:** Падение совпадает с признаком проблемы окружения: признак ошибки инфраструктуры или эмулятора.
- **Как исправить (infra):** Перезапустите на чистом эмуляторе; проверьте adb, эмулятор, хранилище и сеть.
- **Доказательства:**
  - признак ошибки инфраструктуры или эмулятора

<details><summary>Сообщение об ошибке</summary>

```
android.os.DeadObjectException: Process crashed
```
</details>
