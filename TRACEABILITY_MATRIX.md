# Матрица трассируемости: ручные тест-кейсы ↔ автотесты

_Сформировано: 2026-12-12T21:18:47+00:00_

**Покрытие автоматизируемых кейсов: 90.3%** (28/31) · автотестов: 28 · без ссылки: 0 · с неизвестным id: 0

| TMS id | Название | Область | Приоритет | Состояние | Автотесты | Последний прогон |
|---|---|---|---|---|---|---|
| TC-101 | Добавить задачу с корректным названием | Tasks | P0 | 🤖 автоматизирован | `TaskFlowTest.addTask_appearsInList` | –  |
| TC-102 | Добавить несколько задач и проверить счётчик | Tasks | P1 | 🤖 автоматизирован | `TaskFlowTest.addMultipleTasks_updatesCounter` | –  |
| TC-103 | Отметить задачу выполненной и открыть снова | Tasks | P0 | 🤖 автоматизирован | `TaskFlowTest.toggleTask_marksItDoneAndBack` | –  |
| TC-104 | Удалить задачу | Tasks | P1 | 🤖 автоматизирован | `TaskFlowTest.deleteTask_removesItFromList` | –  |
| TC-201 | Добавить целые суммы и проверить итог | Expenses | P0 | 🤖 автоматизирован | `ExpenseFlowTest.addWholeNumberExpenses_updatesCountAndTotal` | –  |
| TC-202 | Добавить дробные суммы и проверить точный итог | Expenses | P0 | 🤖 автоматизирован | `ExpenseFlowTest.addDecimalExpenses_totalIsExact` | –  |
| TC-301 | Отклонить пустое название задачи | Validation | P0 | 🤖 автоматизирован | `NegativeBoundaryTest.emptyTaskTitle_isRejected` | –  |
| TC-302 | Принять название из 50 символов | Validation | P1 | 🤖 автоматизирован | `NegativeBoundaryTest.taskTitleOfExactlyMaxLength_isAccepted` | –  |
| TC-303 | Отклонить название из 51 символа | Validation | P1 | 🤖 автоматизирован | `NegativeBoundaryTest.taskTitleOneOverMaxLength_isRejected` | –  |
| TC-304 | Отклонить пустую сумму расхода | Validation | P0 | 🤖 автоматизирован | `NegativeBoundaryTest.emptyAmount_isRejected` | –  |
| TC-305 | Отклонить нулевую сумму | Validation | P1 | 🤖 автоматизирован | `NegativeBoundaryTest.zeroAmount_isRejected` | –  |
| TC-306 | Принять сумму на верхней границе | Validation | P1 | 🤖 автоматизирован | `NegativeBoundaryTest.amountAtUpperLimit_isAccepted` | –  |
| TC-307 | Отклонить сумму выше верхней границы | Validation | P1 | 🤖 автоматизирован | `NegativeBoundaryTest.amountOneCentOverLimit_isRejected` | –  |
| TC-308 | Отклонить более двух знаков после запятой | Validation | P2 | 🤖 автоматизирован | `NegativeBoundaryTest.amountWithThreeDecimals_isRejected` | –  |
| TC-309 | Принять emoji и unicode в названии | Validation | P2 | ⚠️ пробел | – | –  |
| TC-401 | Выдать разрешение камеры и прикрепить чек | Permissions | P0 | 🤖 автоматизирован | `PermissionTest.camera_2_allow_attachesReceipt` | –  |
| TC-402 | Отказать в разрешении камеры | Permissions | P0 | 🤖 автоматизирован | `PermissionTest.camera_1_deny_showsMessageAndKeepsFormUsable` | –  |
| TC-403 | Выдать разрешение геолокации и отметить расход | Permissions | P1 | 🤖 автоматизирован | `PermissionTest.location_2_allow_tagsExpense` | –  |
| TC-404 | Отказать в разрешении геолокации | Permissions | P1 | 🤖 автоматизирован | `PermissionTest.location_1_deny_showsMessage` | –  |
| TC-405 | Отозвать разрешение в настройках при открытом приложении | Permissions | P2 | 🖐 только вручную | – | –  |
| TC-501 | Поворот экрана со списком задач | Lifecycle | P0 | 🤖 автоматизирован | `LifecycleTest.rotation_keepsTasks` | –  |
| TC-502 | Поворот экрана с формой расхода | Lifecycle | P1 | 🤖 автоматизирован | `LifecycleTest.rotation_keepsUnsavedExpenseInput` | –  |
| TC-503 | Свернуть и восстановить приложение | Lifecycle | P1 | 🤖 автоматизирован | `LifecycleTest.backgroundingTheApp_keepsTasks` | –  |
| TC-504 | Уничтожение процесса и восстановление | Lifecycle | P1 | ⚠️ пробел | – | –  |
| TC-601 | Синхронизация импортирует задачи с сервера | Sync | P0 | 🤖 автоматизирован | `NetworkTest.sync_success_importsRemoteTasks` | –  |
| TC-602 | Синхронизация обрабатывает HTTP 5xx | Sync | P0 | 🤖 автоматизирован | `NetworkTest.sync_serverError_showsFailure` | –  |
| TC-603 | Синхронизация обрабатывает таймаут | Sync | P1 | 🤖 автоматизирован | `NetworkTest.sync_noResponse_timesOut` | –  |
| TC-604 | Синхронизация обрабатывает некорректный JSON | Sync | P1 | 🤖 автоматизирован | `NetworkTest.sync_malformedJson_showsInvalidResponse` | –  |
| TC-605 | Синхронизация обрабатывает обрыв соединения | Sync | P1 | 🤖 автоматизирован | `NetworkTest.sync_connectionDropped_showsNetworkError` | –  |
| TC-606 | Синхронизация в авиарежиме | Sync | P1 | ⚠️ пробел | – | –  |
| TC-701 | Показ баннера с подсказкой | Misc | P3 | 🤖 автоматизирован | `KnownIssuesTest.tipBanner_visibleAfterFixedSleep_isFlaky` | –  |
| TC-702 | Показ баннера с подсказкой (стабильная проверка) | Misc | P3 | 🤖 автоматизирован | `KnownIssuesTest.tipBanner_appearsEventually` | –  |
| TC-801 | Визуальная проверка тёмной темы | Visual | P2 | 🖐 только вручную | – | –  |
| TC-802 | Доступность: TalkBack озвучивает все элементы | Accessibility | P2 | 🖐 только вручную | – | –  |
