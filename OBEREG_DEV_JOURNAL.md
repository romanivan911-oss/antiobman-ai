# Инженерный журнал проекта «Оберег» (`C:\dev\sovetnik`)
**Дата фиксации:** 13 декабря 2026 г.  
**Релизный тег:** `v2.0.0-split-domains` (ветка `refactor/multi-module`)  
**Продукты в монорепозитории:**
1. **«Оберег: Антимошенник»** (`:app`, `com.sovetchik.antiscam`) — защита от телефонного мошенничества.
2. **«Оберег: Здоровье»** (`:app-obereg`, `com.sovetchik.health`) — персональный дневник здоровья, напоминания, контроль безопасности и связь с близкими.

---

## 1. Как мы пишем код и взаимодействуем (Рабочий протокол)

В ходе работы выработался чёткий, воспроизводимый инженерный конвейер:

1. **Автоматизация через локальный Python-раннер (`fix.py`):**
   * Вместо ручного копирования десятков файлов в IDE каждое изменение оформляется в виде автономного Python-скрипта (`fix.py`), который:
     * атомарно записывает или обновляет Kotlin/XML/Gradle-файлы в `C:\dev\sovetnik`;
     * сразу запускает целевую сборку или JVM-тесты (`gradlew.bat :core-health:test`, `:platform-health:assembleDebug`, `:app-obereg:assembleDebug`);
     * при успехе автоматически фиксирует атомарный коммит в Git (`git add -A && git commit -m "..."`).
2. **Дробление крупных изменений на короткие шаги:**
   * Любой крупный блок кода (> 120–150 строк) разбивается на 2–3 компактные части (`Часть 1`, `Часть 2`, `Часть 3`), чтобы исключить обрыв текста при передаче и гарантировать синтаксическую целостность.
3. **Разделение логики и платформы (Pure JVM vs Android):**
   * Вся бизнес-логика, парсеры, пороги, правила профилей и валидаторы пишутся в модулях `:core-*` на чистом Kotlin без зависимостей от Android SDK. Это позволяет прогонять юнит-тесты на JVM за 1–2 секунды без запуска эмулятора.
4. **Автоматизированный аудит бинарников (`.dex` и `AndroidManifest.xml`):**
   * После сборки APK запускается Python-сканер `.dex`-файлов внутри архивов `.apk`, который проверяет отсутствие запрещённых классов и строк между доменами (`0 УТЕЧЕК`).
5. **Прямая установка и проверка на реальном устройстве через `adb`:**
   * Готовые `.apk` заливаются на подключённый по USB смартфон через `adb install -r -g` с предварительной очисткой конфликтующих пакетов.

---

## 2. Герметичная 10-модульная архитектура

Главная архитектурная цель — **полная изоляция двух продуктов** при сохранении общей инженерной базы. Ни один класс или строка антимошеннического ядра не попадает в «Оберег: Здоровье», и наоборот.

```text
                        ┌──────────────────────┐
                        │    :core-common      │ (Pure JVM: Caregiver, EventRecord,
                        │  (нейтральное ядро)  │  AlertMessage, CommonState, Rules)
                        └──────────┬───────────┘
                 ┌─────────────────┴─────────────────┐
                 ▼                                   ▼
      ┌────────────────────┐              ┌────────────────────┐
      │   :core-antiscam   │              │    :core-health    │
      │ (Pure JVM: фразы,  │              │ (Pure JVM: пороги, │
      │  скоринг риска)    │              │  10 профилей,      │
      └─────────┬──────────┘              │  SummaryGuard)     │
                │                         └─────────┬──────────┘
                ▼                                   ▼
   ┌─────────────────────────┐         ┌─────────────────────────┐
   │  Платформенные модули:  │         │  Платформенные модули:  │
   │  • :platform-core       │         │  • :platform-core       │
   │  • :platform-audio      │         │  • :platform-audio      │
   │  • :platform-alert      │         │  • :platform-alert      │
   │  • :platform-ai (Gemma) │         │  • :platform-health     │
   └────────────┬────────────┘         └────────────┬────────────┘
                │ (НЕТ связи с health)              │ (НЕТ связи с ai и antiscam)
                ▼                                   ▼
┌───────────────────────────────┐   ┌───────────────────────────────┐
│             :app              │   │          :app-obereg          │
│    «Оберег: Антимошенник»     │   │      «Оберег: Здоровье»       │
│  com.sovetchik.antiscam       │   │  com.sovetchik.health         │
│  • Фиолетово-индиговая тема   │   │  • Изумрудно-бирюзовая тема   │
│  • 0 утечек health в .dex     │   │  • 0 утечек antiscam/ai в .dex│
└───────────────────────────────┘   └───────────────────────────────┘
```

### Матрица проверки изоляции `.dex`
* **`app-obereg-debug.apk` (~97.9 МБ):** проверен на отсутствие `BuiltInCategories`, `GemmaAnalyzer`, «код из смс», «безопасный счет», «служба безопасности», `CallScreeningService` -> **0 утечек**.
* **`app-debug.apk` (~148.3 МБ):** проверен на отсутствие `SeniorGuardService`, `MedicalDiaryStore`, `HealthConnectBridge`, `MedicalPdfGenerator`, `WearableBridge`, `HealthProfileCatalog` -> **0 утечек**.

---

## 3. Ключевые инженерные решения и принципы безопасности («Оберег: Здоровье»)

### 3.1. Правило 4 глаголов (Медицинская безопасность)
Приложение **не является медицинским изделием и не ставит диагнозы**. Все тексты интерфейса, уведомлений и сводок для врача строятся строго вокруг 4 разрешённых действий:
1. **Записывает** (давление, пульс, сахар, ХЕ, инсулин, приём/пропуск лекарств, эпизоды, циклы, температуру).
2. **Напоминает** (о замерах, приёме препаратов, утреннем чек-ине, сроке автоинжектора, дыхательной практике).
3. **Показывает** (динамику, выход за порог, заданный самим пользователем, средние Утро/Вечер, карту ICE).
4. **Сообщает близким** (строго по правилам выбранного профиля или при нажатии/голосовом вызове SOS).

Запрещённые слова (*«диагноз»*, *«симптом»*, *«норма»*, *«болезнь»*, *«лечение»*, *«рекомендую»*, *«примите»*, *«выявляет»*) заблокированы на уровне авто-фильтра `SummaryGuard`.

### 3.2. Защита от галлюцинаций в отчётах для врача (`PeriodFacts` + `SummaryGuard`)
* Вся статистика за период (число замеров, в пределах порога, выходов за порог, точные даты и время, вечерние выходы, пропуски лекарств, средние Утро/Вечер) вычисляется **детерминированным кодом** в `FactsBuilder` и `HypertensionSplitCalculator`.
* `SummaryGuard.sanitize(candidateText, facts)` проверяет любой итоговый текст:
  * извлекает все числа из текста и сверяет их с разрешённым набором чисел из `PeriodFacts`;
  * проверяет отсутствие запрещённых медицинских глаголов;
  * при малейшем отклонении или выдуманном числе отклоняет текст и подставляет эталонный шаблон `facts.toTemplateText()`.

### 3.3. Единый голосовой ввод + Карточки подтверждения (`DraftCardBuilder` + `VoiceCardsPanel`)
* Пользователь нажимает одну крупную кнопку **«🎙️ Сказать Оберегу»** и произносит произвольную фразу (например: *«Утром забыл выпить ту белую таблетку, давление 150 на 95, напиши дочке что всё нормально»*).
* Движок раскладывает речь на отдельные черновые карточки:
  1. **Карточка лекарства (`MedicationCard`):** если название не распознано однозначно — требует уточнить препарат из локальной таблетницы (`needsClarification = true`), при словах *«утром забыл» / «вчера»* ставит тег `MeasurementSource.RETROSPECTIVE` (*задним числом*).
  2. **Карточка измерения (`MeasurementCard`):** показывает цифры и предупреждает, если значение превышает порог пользователя (`140/90`).
  3. **Карточка сообщения близким (`CaregiverMessageCard`):** если в речи есть «всё нормально», а рядом зафиксирован выход за порог, срабатывает `RuleEngine.messageContradictsMeasurement` и выводятся 3 явных кнопки: **[Добавить к сообщению показатели]** · **[Отправить как есть]** · **[Не отправлять]**.
* Общая кнопка **«Записать подтверждённое»** заблокирована (`canCommitAll == false`), пока пользователь не подтвердит или не уберёт каждую карточку.

---

## 4. Реестр 10 профилей здоровья (`HealthProfileCatalog`)

Пользователь может выбрать один или несколько профилей при первом запуске или в любой момент с главного экрана:

| № | Профиль | Что записывает | Что напоминаем | Что уходит близким (правила по умолчанию) |
| :- | :--- | :--- | :--- | :--- |
| 1 | **60+, одинокое проживание** (`SENIOR`) | АД, пульс, самочувствие, приём лекарств, ответ на утренний вопрос | Измерить АД утром и вечером, принять лекарство, утренний чек-ин, зарядить телефон | «Не ответил на утренний вопрос 20 минут», «пропущено критическое лекарство», «заряд ниже 15%», «нажал SOS», «телефон резко упал, ответа нет» |
| 2 | **Женское здоровье, цикл** (`WOMENS_HEALTH`) | День цикла, симптомы, энергия, боль, сон, настроение | Отметить начало цикла, плановое обследование (по дате пользователя), приём препаратов | **Ничего по умолчанию** (`silentByDefault = true`). Только ручной SOS |
| 3 | **Беременность** (`PREGNANCY`) | Неделя, АД, вес, отёки (да/нет), счётчик шевелений (+1), витамины, визиты, обменная карта | Измерить АД, принять витамины, отметить шевеления, приём у врача, сдать анализы | «Нет отметок N дней», «АД выше вашего порога — предложили связаться с врачом», SOS |
| 4 | **Гипертония, ССС** (`HYPERTENSION_HEART`) | АД **утро и вечер раздельно**, пульс, лекарства, самочувствие | Измерить дважды в день, принять таблетку, собрать дневник перед приёмом врача | «АД выше порога», «пульс в покое выше или ниже порога (50–100)», «нет записей N дней» |
| 5 | **Диабет 1 и 2 типа** (`DIABETES`) | Глюкоза (ммоль/л), ХЕ, доза инсулина или таблетки, время приёма | Измерить сахар, принять препарат, записать ХЕ, повторить замер при низком значении | «Сахар ниже порога», «пропущен препарат», SOS |
| 6 | **Неврология: эпилепсия, постинсульт, Паркинсон** (`NEURO_EPISODES`) | Журнал приступов вручную (когда, сколько, что было), приём препаратов, сон, падения | Принять противосудорожное, отметить приступ, визит к врачу, проверка запаса препарата | «Пропущен препарат», «нажал SOS», «телефон резко упал, ответа нет N минут» |
| 7 | Респираторные: астма, ХОБЛ (RESPIRATORY) | Нажатия ингалятора (счётчик за 24 ч), сатурация из Health Connect, кашель/одышка, базовый препарат | Базовая терапия, плановый приём, срок годности ингалятора | «Ингалятор чаще 4 раз за 24 часа», «пропущена базовая терапия», SOS |
| 8 | Аллергии, риск анафилаксии (ALLERGY_ANAPHYLAXIS) | Перечень аллергенов, дата последней реакции, автоинжектор и его срок годности, карта ICE, личное кодовое слово | Проверить срок автоинжектора, обновить карту ICE, приём антигистаминного | SOS, в том числе голосом по кодовому слову (AllergySosDetector). Вместе с тревогой — карта аллергенов и инструкция для окружающих |
| 9 | Реабилитация после операции или травмы (POST_OP_REHAB) | Боль по шкале, температура (°C), состояние шва текстом, шаги, препараты курсом | Антибиотик и антикоагулянт по часам, измерить температуру, ограничение нагрузки, визит к врачу | «Температура выше порога N часов», «пропущен препарат курса», SOS |
| 10 | Паника, стресс, нарушения сна (ANXIETY_SLEEP) | Эпизоды (когда, сколько длилось), дыхательная техника 4–7–8 / «Квадрат», сон, настроение, триггеры | Дыхательная практика, дневник сна, препараты, если назначены | Ничего по умолчанию (silentByDefault = true). Только ручной SOS |

---

## 5. Полный реестр путей и файлов проекта (`C:\dev\sovetnik`)

### 5.1. Инструменты сборки и скриптовый раннер
* **Корень репозитория:** `C:\dev\sovetnik`
* **Конфигурация модулей:** `C:\dev\sovetnik\settings.gradle.kts` (10 модулей)
* **Скриптовый раннер разработки:** `C:\Users\444\PycharmProjects\PythonProject6\fix.py`
* **Виртуальное окружение Python:** `C:\Users\444\PycharmProjects\PythonProject6\.venv\Scripts\python.exe` (установлен `Pillow` для генерации графических ресурсов)

### 5.2. Чистое доменное ядро `:core-health` (Pure JVM + Unit-тесты)
* `core-health/src/main/kotlin/com/sovetchik/core/health/HealthModels.kt` — `HealthProfile` (10 профилей), `Biomarker` (16 показателей), `Measurement` (с флагами `LIVE` / `RETROSPECTIVE` и `isEvening`), `UserThreshold`, `MedicationItem`, `IceCard` (с `voiceCodeWord`, `autoInjectorExpiry`, `bystanderInstructions`).
* `core-health/src/main/kotlin/com/sovetchik/core/health/RuleEngine.kt` — проверка пользовательских порогов без диагнозов и детектор противоречивых сообщений близким (`messageContradictsMeasurement`).
* `core-health/src/main/kotlin/com/sovetchik/core/health/PeriodFacts.kt` — `PeriodFacts`, `FactsBuilder`, `SummaryGuard` (блокировка выдуманных чисел и запрещённых медицинских глаголов).
* `core-health/src/main/kotlin/com/sovetchik/core/health/VoiceDraftCards.kt` — `DraftCard` и `DraftCardBuilder` (разбор речи в карточки подтверждения с проверкой неоднозначности лекарства и маркировкой задним числом).
* `core-health/src/main/kotlin/com/sovetchik/core/health/HealthProfileCatalog.kt` — спецификации всех 10 профилей и матрица прав отправки близким (`canSendAutoAlert`).
* `core-health/src/main/kotlin/com/sovetchik/core/health/SeniorCheckInPolicy.kt` — правила утреннего чек-ина (окно 08:00–11:59, таймаут 20 минут) и контроля заряда батареи `< 15%`.
* `core-health/src/main/kotlin/com/sovetchik/core/health/AllergySosDetector.kt` — нормализованный детектор голосового кодового слова SOS и сборщик пакета аллергенов + инструкции для окружающих.
* `core-health/src/main/kotlin/com/sovetchik/core/health/HypertensionSplitStats.kt` — `HypertensionSplitCalculator` и `MorningEveningBpStats` (раздельные средние АД Утро / Вечер и проверка пульса в покое 50–100).
* `core-health/src/test/kotlin/com/sovetchik/core/health/HealthCoreTest.kt` — набор JVM-тестов для всех правил домена.

### 5.3. Платформенный слой `:platform-health` (Android)
* `platform-health/src/main/kotlin/com/sovetchik/core/store/MedicalDiaryStore.kt` — хранение записей АД/пульса и медикаментов.
* `platform-health/src/main/kotlin/com/sovetchik/core/store/HealthProfileStore.kt` — хранение активных профилей (`Set<HealthProfile>`), таблетницы (`List<MedicationItem>`) и журнала показателей (`List<Measurement>`).
* `platform-health/src/main/kotlin/com/sovetchik/service/SeniorGuardService.kt` — фоновый Foreground-сервис 24/7: контроль удара/неподвижности (`SeniorGuardEngine`), связь с часами (`WearableBridge`), мониторинг заряда `< 15%` и 20-минутный таймер утреннего чек-ина.
* `platform-health/src/main/kotlin/com/sovetchik/platform/HealthAiSummarizer.kt` — формирование текстовой сводки за период с включением раздельных средних Утро/Вечер и фильтрацией через `SummaryGuard`.
* `platform-health/src/main/kotlin/com/sovetchik/platform/MedicalPdfGenerator.kt` — генерация и отправка PDF-отчёта для лечащего врача.
* `platform-health/src/main/kotlin/com/sovetchik/platform/AudioHealthVerifier.kt` — 7-секундная акустическая проверка обстановки вокруг при отсутствии ответа на тревогу.
* `platform-health/src/main/kotlin/com/sovetchik/screen/VoiceCardsSheet.kt` — UI-панель карточек подтверждения после голосовой фразы (`VoiceCardsPanel`).
* `platform-health/src/main/kotlin/com/sovetchik/screen/ProfileSelectorScreen.kt` — экран выбора одного или нескольких из 10 профилей здоровья.
* `platform-health/src/main/kotlin/com/sovetchik/screen/MedicationsScreen.kt` — локальная таблетница (препарат, доза, часы приёма, критичность, отметка «Принял» / «Пропустил»).
* `platform-health/src/main/kotlin/com/sovetchik/screen/IceCardScreen.kt` — экстренная карта ICE (`IceCardStore`) + переход в системную «Экстренную информацию» Android (`USER_EMERGENCY_INFO`).
* `platform-health/src/main/kotlin/com/sovetchik/screen/BreathingTimerCard.kt` — дыхательный таймер **4–7–8 / «Квадрат 4–4–4–4»** с вибросигналами смены фаз.
* `platform-health/src/main/kotlin/com/sovetchik/screen/HypertensionSplitCard.kt` — раздельная запись АД (**🌅 Утро / 🌆 Вечер**) и пульса с отображением текущих средних.

### 5.4. Приложение `:app-obereg` (`com.sovetchik.health`) и тема `:platform-core`
* `platform-core/src/main/kotlin/com/sovetchik/screen/Theme.kt` — единая дизайн-система `SovetnikTypography` + переключатель палитр `OberegPalette.ANTISCAM` (`#6750A4` / `#BB86FC`) и `OberegPalette.HEALTH` (`#00695C` / `#4DB6AC`, фон `#F3F8F6` / `#0E1715`).
* `app-obereg/src/main/kotlin/com/sovetchik/health/MainActivity.kt` — точка входа, запускающая `SovetchikTheme(palette = OberegPalette.HEALTH)`.
* `app-obereg/src/main/kotlin/com/sovetchik/health/AppRoot.kt` — навигация и бизнес-связка всех экранов, голосовых карточек, профилей и экстренных уведомлений.
* `app-obereg/src/main/kotlin/com/sovetchik/health/MainScreen.kt` — главный экран с кнопкой SOS (удержание 2 сек), кнопкой «🎙️ Сказать Оберегу» и динамическими виджетами выбранных профилей.
* `app-obereg/src/main/res/drawable-nodpi/ic_launcher_health.png` — фирменная иконка «Оберег: Здоровье» (золотой рельефный щит с белым сердцем и линией пульса на изумрудно-бирюзовом фоне).
* `app-obereg/src/main/AndroidManifest.xml` — изолированный манифест приложения здоровья без разрешений и служб антимошенника.

### 5.5. Собранные APK-артефакты
1. **«Оберег: Здоровье»:** `C:\dev\sovetnik\app-obereg\build\outputs\apk\debug\app-obereg-debug.apk`
2. **«Оберег: Антимошенник»:** `C:\dev\sovetnik\app\build\outputs\apk\debug\app-debug.apk`

---

## 6. Хронология ключевых коммитов (`refactor/multi-module`)
* `feat(arch): isolate domains into 10 leak-free modules (:core-common/antiscam/health + :platform-*)` — разделение монолита на 10 герметичных модулей.
* `feat(health): implement :core-health rules, PeriodFacts, SummaryGuard, VoiceCardsPanel and ICE card` — ядро правил, анти-галлюцинации, карточки подтверждения речи и карта ICE.
* `f07de4f` — `feat(theme): differentiate Obereg Health with emerald-teal palette while preserving shared design system` — изумрудно-бирюзовая палитра для «Оберег: Здоровье».
* `4ba44be` — `feat(profiles): implement all 10 health profiles, adaptive quick actions and privacy-by-default caregiver alert rules` — все 10 профилей и приватность по умолчанию.
* `e75f362` — `feat(medications): add local pillbox screen, intake logging and critical missed-dose caregiver alerts` — локальная таблетница.
* `3df18ba` — `feat(senior): add morning 20-min check-in prompt and <15% battery caregiver alert` — утренний 20-минутный чек-ин и контроль заряда батареи `< 15%`.
* `a55d103` — `feat(allergy): add voice SOS code-word detector and ICE allergen/bystander payload` — голосовое кодовое слово SOS с картой аллергенов.
* `78cddbb` — `feat(breathing): add interactive 4-7-8 and Box 4-4-4-4 breathing timer with haptic phase cues` — дыхательный таймер 4–7–8 / «Квадрат».
* `70f662d` — `feat(hypertension): add split morning/evening BP tracking, resting pulse check and doctor averages` — раздельная фиксация АД Утро/Вечер и средние для врача.
* `fix(icon): use direct @drawable/ic_launcher_health for reliable launcher rendering` — установка изумрудно-бирюзовой иконки щита с сердцем.

---

## 7. Предложения на следующий этап (после полевого теста)
1. **Сборка подписанных релизных бандлов (`bundleRelease` / `.aab`):** настройка `signingConfigs` и генерация оптимизированных релизных пакетов с R8/ProGuard для публикации в RuStore и Google Play.
2. **Точные будильники напоминаний (`AlarmManager` / `WorkManager`):** планирование локальных звуковых напоминаний по часам приёма препаратов из таблетницы и двукратных замеров АД (утро/вечер).
3. **Голосовой ввод кодового слова в фоновом режиме (по желанию пользователя):** расширение `SeniorGuardService` опциональным детектором ключевой фразы без нажатия на экран для профиля «Аллергии, риск анафилаксии».
