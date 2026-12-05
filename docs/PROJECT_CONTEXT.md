# CalculatorCNC — Контекст и архитектура проекта

Этот документ служит картой проекта для быстрого ввода в контекст (включая браузерный Gemini, подключённый к GitHub-репозиторию `danil333376666-glitch/mobile-apps`).

---

## 1. Общая информация и сборка

- **Назначение:** Android-приложение для инженеров, токарей/фрезеровщиков ЧПУ и повседневных расчётов: инженерный калькулятор, конвертер единиц + каталог из 48 специализированных инструментов, «Мастерская» с ЧПУ-модулями, справочниками стоек (HAAS ST10 и др.), ревизором УП (`.nc`) и бытовыми расчётами.
- **Репозиторий:** `danil333376666-glitch/mobile-apps` (основная ветка: `main`).
- **Package / Application ID:** `com.cnc.calculator`
- **Версия приложения:** `versionName = "3.3.0"`, `versionCode = 29` (`app/build.gradle.kts`)
- **SDK и тулчейн:**
  - `compileSdk = 35`, `targetSdk = 35`, `minSdk = 26`
  - Android Gradle Plugin (AGP): `8.7.3`
  - Kotlin: `2.0.21` (плюс часть модуля `revisor` на **Java 17**)
  - JDK: `17`
  - Jetpack Compose BOM: `2024.12.01`, Material 3 (`androidx.material3`)
  - DI-фреймворков (Hilt/Koin) **нет** — состояние держится через `CalculatorViewModel`, `CncProgramLibraryViewModel`, `AppThemeState` и синглтоны/репозитории.
  - Release-сборка использует `isMinifyEnabled = true`, `isShrinkResources = true` (R8).
- **Сборка и тесты:**
  - Debug APK: `gradlew.bat assembleDebug` (Windows) / `./gradlew assembleDebug` (Linux/macOS)
  - Unit-тесты: `./gradlew testDebugUnitTest` (или `:app:testDebugUnitTest`)
  - CI workflow: `.github/workflows/android-build.yml` (`workflow_dispatch` — ручной запуск сборки APK и `testDebugUnitTest`).

---

## 2. Манифест и разрешения

Файл: `app/src/main/AndroidManifest.xml`
- Разрешения: `INTERNET` (курс валют ЦБ РФ в `CurrencyRates.kt`), `POST_NOTIFICATIONS`, `SCHEDULE_EXACT_ALARM`, `RECEIVE_BOOT_COMPLETED` (таймеры Мастерской).
- Единственная Activity: `com.cnc.calculator.MainActivity` (`screenOrientation="portrait"`, `enableEdgeToEdge`).
- BroadcastReceiver: `.timers.WorkshopTimerReceiver` (восстановление будильников таймеров после перезагрузки или выдачи `SCHEDULE_EXACT_ALARM`).

---

## 3. Навигация и жесты (`MainActivity.kt`)

Навигация построена не через Navigation Compose, а через **многослойный `Box` с физикой пружин (`Animatable`) и единым `pointerInput` перехватчиком жестов** + поэтапный прогрессивный прогрев слоёв (`isPanelsWarm`, `isConverterWarm`, `isWorkshopWarm`, `isToolsCatalogWarm`) и GPU-размытие (`rememberDuoBlurCache` из `BlurEffects.kt`).

### Карта экранов и переходов из базового экрана (`CalculatorScreen`)
- **Базовый слой:** `CalculatorScreen` (`ui/screens/CalculatorScreen.kt`)
- **Свайп вправо** → открывается панель истории вычислений (`HistoryPanel.kt`)
- **Свайп вверх** → открывается панель научных функций (`ScientificKeypad.kt`)
- **Свайп вниз** → открывается **Конвертер единиц** (`UnitConverterScreen.kt`, вкладка 1)
  - Повторный **свайп вниз** (или кнопка каталога) → **Каталог инструментов** (`ToolsCatalogScreen.kt`, вкладка 2: 48 инструментов, Избранное со страницами и Недавнее)
  - Клик по инструменту → **Детальный экран инструмента** (`ToolDetailScreen.kt`)
- **Свайп влево в любом месте калькулятора** → открывается **«Мастерская»** (`WorkshopScreen.kt`)
  - Возврат обратно на калькулятор: свайп вправо со вкладки `HOME` или системная кнопка «Назад».
- **Верхние оверлеи (поверх всего):** `TooltipOverlay` и `ClipboardPopupOverlay` (контекстное меню копирования/вставки/тостов).

---

## 4. Структура кода (`app/src/main/java/com/cnc/calculator/`)

### 4.1. Точка входа, ViewModel и тема
- `MainActivity.kt` — `ComponentActivity`, edge-to-edge, оркестрация слоёв и свайп-жестов (`ActiveGestureMode`), `BackHandler`, синхронизация `CalculatorUiState` → `AppThemeState`.
- `viewmodel/CalculatorViewModel.kt` — `AndroidViewModel`:
  - `CalculatorUiState`: выражение, курсор, превью, ошибки/уведомления лимита, научный режим (RAD/DEG, 2nd), история (`HistoryItem`), состояние конвертера и калькулятора чаевых (`TipField`), страницы избранных инструментов (`favoritePages`), недавние (`recentTools`), избранные модули Мастерской (`workshopFavorites`), сохранённые резьбы (`favoriteThreads`), настройки (тёмная тема, акцент `0..4`, звук/громкость, вибрация, `keepScreenOn`, Liquid Glass, точность `2..4`, анимация символов, подсветка операторов, разделитель тысяч, подсказки, марка стойки ЧПУ по умолчанию, лимит оборотов шпинделя).
- `ui/theme/Color.kt`, `ui/theme/Theme.kt` — светлая и тёмная темы, 5 цветовых акцентов (`AppAccentPresets`: Изумруд, Кобальт, Янтарь, Аметист, Бирюза), глобальный реактивный объект `AppThemeState`.
- `audio/SoundManager.kt` — `SoundPool` с асинхронной инициализацией на `Dispatchers.IO` (звуки нажатий `DIGIT`, `CLEAR`, `EQUAL`).

### 4.2. Экраны (`ui/screens/`)
- `CalculatorScreen.kt` — основной калькулятор, анимированный дисплей, научная панель и выдвижная история.
- `UnitConverterScreen.kt` — 9 быстрых категорий (`ConverterCategory`: Площадь, Длина, Температура, Объём, Масса, Данные, Скорость, Время, Чаевые).
- `ToolsCatalogScreen.kt` — каталог 48 инструментов (`ToolSection`: Алгебра, Геометрия, Конвертеры единиц, Финансы, Здоровье, Дата и время, Другое), постраничное Избранное (до 9 на странице) с drag-and-drop перестановкой и Недавние.
- `ToolDetailScreen.kt` — реализации всех 48 инструментов из `ToolId`.
- `WorkshopScreen.kt` — «Мастерская» с `HorizontalPager` на 4 вкладках (`WorkshopBottomTab`) и нижней панелью `LiquidGlassBottomBar` (+ `AppSettingsDialog`):
  1. `HOME` («Мастерская») — повседневные/бытовые модули (`WorkshopRegistry.everydayModules`).
  2. `REFERENCE` («Справочник») — `WorkshopReferenceScreen.kt` (`WorkshopReferenceTab`): формулы и справочные карточки с поиском, подвкладками (`ReferenceCategory`) и группами ISO материалов.
  3. `CNC` («ЧПУ») — `WorkshopCncCodesTab`: 3 верхние плитки (`G-коды`, `M-коды`, `Программы`) + сетка ЧПУ-модулей (`WorkshopRegistry.cncModules`).
     - Плитка `Программы` открывает **Ревизор / Библиотеку программ ЧПУ**: `CncProgramLibraryScreen.kt`, `CncProgramLibraryPages.kt`, `CncProgramLibraryDetails.kt`, `CncLibraryFastScroll.kt`, `CncProgramLibraryViewModel.kt`.
  4. `FAVORITES` («Избранное») — избранные плитки Мастерской и сохранённые резьбы (добавляются/удаляются долгим нажатием).
- `WorkshopTabGestures.kt` — логика горизонтальных свайпов между вкладками Мастерской (с защитой зоны таб-бара Справочника).

### 4.3. Модули Мастерской (`ui/screens/workshop/`)
- **ЧПУ-модули (`WorkshopRegistry.cncModules`):**
  - `RPM_G50` → `WorkshopG50Screen.kt` (Vc, обороты, ограничение G50, точка перехода)
  - `THREAD` → `WorkshopThreadScreen.kt` (метрические M, дюймовые UNC/UNF/UNEF, трапецеидальные Tr, трубные G; наружная/внутренняя, проходы, сверло, избранное)
  - `KNURLING` → `WorkshopKnurlingScreen.kt` (прямая/сетчатая накатка, давлением/резанием, варианты числа зубьев и диаметра заготовки)
  - `MASS` → `WorkshopMassScreen.kt` (круг, труба, квадрат, прямоугольник, шестигранник, профильная труба + наглядный бейдж веса `WeightBadgeIcon` / `WeightBadgeTier`)
  - `TOLERANCES` → `WorkshopTolerancesScreen.kt` (ЕСДП: отверстия/валы/посадки, а также ГОСТ 30893.1, ОСТ 1 02578-86, ОСТ 4Г0.070.014)
  - `MATERIALS` → `WorkshopMaterialsScreen.kt` (8 групп материалов, аналоги, плотность, химсостав, свариваемость, режимы точения/фрезерования/сверления)
  - `QUICK_CALC` → `WorkshopQuickCalcScreen.kt` (16 режимов `QuickCalcMode`: компенсация фаски, конусность, шероховатость Ra/Rz и машинное время, пересчёт заготовки квадрат/шестигранник, делительная окружность отверстий, мощность резания, заход сверла, прямоугольный и произвольный треугольники, подача фрезы, хорда/дуга/стрелка, твёрдость HRC/HB/HV/МПа, партия, скорость резания, перевод подач, тепловое расширение, шаг многозаходной резьбы)
  - `HAAS_ST10` → `WorkshopHaasScreen.kt` (G-коды, M-коды, ошибки/алармы, схемы и примеры программ Haas ST10)
  - `BATCH_TIME`, `BAR_CUT` → `WorkshopProductionScreens.kt` (время партии и выпуск за смену; раскрой прутка с шириной реза и зажимом)
- **Повседневные модули (`WorkshopRegistry.everydayModules`):**
  - `UNIT_PRICE`, `RENOVATION`, `DATES` → `WorkshopEverydayScreens.kt` (сравнение цен «Что дешевле?», ремонт: краска/обои/покрытия, даты и сроки)
  - `TRIP_COST` → `WorkshopAdditionalCalc.kt` (расходы на поездку)
  - `TIMERS` → `WorkshopTimersScreen.kt` + `timers/WorkshopTimers.kt` (несколько именованных таймеров с `AlarmManager` и уведомлениями)
  - `PHOTO_PRINT` → `WorkshopPhotoPrintScreen.kt` + `data/PrintPhotoFiles.kt` + `logic/PhotoPrintLayout.kt` (кадрирование и оценка DPI под печать)
  - `WORLD_TIME` → `WorkshopWorldTimeScreen.kt` + `WorldTimeArtwork.kt` + `data/WorldClockCities.kt` (время по городам/часовым поясам)
- Общие UI-примитивы Мастерской: `WorkshopUiCommon.kt` (`WorkshopPalette`, `WsCard` и др.).

### 4.4. Переиспользуемые компоненты (`ui/components/`)
- `AnimatedCalcButton.kt` — кнопки калькулятора с анимацией и свечением (`ButtonGlowStyle`).
- `BlurEffects.kt` — `DuoBlurCache`, расчёт кривых входящего/исходящего размытия (`incomingUnfoldBlurFraction`, `outgoingRecedeBlurFraction`).
- `ClipboardPopupOverlay.kt` — системное всплывающее меню Копировать / Выбрать всё / Вставить и тосты.
- `CustomIcons.kt`, `WeightBadgeIcon.kt` — векторные иконки и бейджи массы.
- `DisplayArea.kt`, `EditableNumberText.kt` — редактируемый текстовый дисплей с курсором, выделением, группировкой разрядов и анимацией символов.
- `HistoryPanel.kt`, `ScientificKeypad.kt` — выдвижные панели калькулятора.
- `TooltipOverlay.kt` — всплывающие подсказки при удержании.

### 4.5. Расчётная логика (`logic/`), модели (`model/`) и данные (`data/`)
- `logic/MathEvaluator.kt` — рекурсивный парсер математических выражений (поддержка тригонометрии RAD/DEG, факториалов, процентов, форматирования и маппинга позиций курсора).
- `logic/ConverterLogic.kt` — базовые 9 категорий конвертера.
- `logic/ToolsMathEngine.kt` — расширенные конвертеры и математика для `ToolDetailScreen` (НОД/НОК, проверка простоты Миллера–Рабина и факторизация, римские числа, факториалы через `BigInteger` и др.).
- `logic/WorkshopG50Logic.kt`, `logic/ThreadEngine.kt`, `logic/KnurlingEngine.kt`, `logic/MassEngine.kt`, `logic/ToleranceEngine.kt`, `logic/QuickCalcEngine.kt`, `logic/BarCutEngine.kt`, `logic/EverydayCalculations.kt`, `logic/PhotoPrintLayout.kt`.
- `model/CalculatorModels.kt`, `model/WorkshopModels.kt`, `model/ToolsCatalogModels.kt`.
- `data/HaasDatabase.kt` (~2060 строк), `data/MaterialsDatabase.kt` (~1920 строк), `data/AdditionalWorkshopMaterials.kt`, `data/CncControllersDatabase.kt` (8 брендов: HAAS, FANUC, SIEMENS, MAZAK, OKUMA, HEIDENHAIN, BALTSYSTEM, GSK), `data/WorkshopReferenceData.kt`, `data/CurrencyRates.kt` (загрузка и кэш XML-курсов ЦБ РФ), `data/HistoryStorage.kt`, `data/ToolsPrefsStorage.kt`, `data/WorldClockCities.kt`, `data/PrintPhotoFiles.kt`.

### 4.6. Модуль ревизора и библиотеки УП (`revisor/`)
Смешанный Java + Kotlin пакет для импорта бэкапов станков (`.nc`), анализа и сравнения программ ЧПУ:
- `revisor/model/` (Java): `CncProgram`, `AnalysisReport`, `AuditFinding`, `DiffLine`, `MachineComparison`.
- `revisor/engine/`:
  - Java: `NcParser` (включая `decodeSmart`), `NcAnalyzer`, `LineDiffEngine`, `MachineCompareEngine`, `ExportManager` (чистый `.nc`, чек-лист, сводка, деление на 2 части), `DemoBackupProvider`.
  - Kotlin: `CncProgramInsights.kt` (`analyzeCncCode`, поиск/ранжирование, группировка стадий наладки `findCncSetupGroups`).
- `revisor/storage/` (Java): `AppStateStore` (кэширование `cached_machine1.nc`/`cached_machine2.nc`, пометки на удаление, избранное в `SharedPreferences`), `RevisorStoreProvider`.

---

## 5. Тесты (`app/src/test/java/com/cnc/calculator/logic/`)

- `CalculatorRegressionTest.kt`
- `EverydayCalculationsTest.kt`
- `PhotoPrintLayoutTest.kt`
- `RevisorEngineTest.kt`
- `WorkshopEnginesTest.kt`

---

## 6. Правила работы и публикации (из `AGENTS.md`)

- Ветки/PR создаются от актуальной `origin/main` репозитория `danil333376666-glitch/mobile-apps`.
- В коммит добавляются только файлы задачи; локальные настройки, ключи подписи и артефакты сборки не коммитятся.
- Сборку APK через GitHub Actions (`.github/workflows/android-build.yml`) запускать **только по отдельной просьбе пользователя**.
