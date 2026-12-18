# Expense Tracker (FNI-421 Phase 1 & Phase 2)

Native Android (Jetpack Compose + XML Views + Room + Intents) upgraded in **Phase 2** with **Agentic LLM Control (Gemini Function Calling + Multi-Step Tool Loop)**, an **Outside Flutter Companion Project** (`flutter_companion/`), and **Automated Tests (JUnit + Mockito + Espresso / Compose UI)**.

## Team (6 Members)
### Phase 1
- **Saad** — Project setup, Room entities, DAO, Database
- **Youssef** — Repository, ViewModel (`StateFlow`), MainActivity & explicit Intent
- **Ashraf** — Compose Home Screen (`ExpenseScreen`) & `ExpenseCard`
- **Moaaz** — Compose `AddExpenseDialog`, `CategoryChipRow` & form validation
- **Gamil** — XML-in-Compose `SpendingBanner` (`view_banner.xml`), README & ACM Abstract
- **Shalaby** — Full XML `ExpenseDetailActivity` (`activity_expense_detail.xml`), edit/delete & implicit share Intent

### Phase 2
- **Saad** — Gradle test/network setup, Room DAO search/delete queries, `BudgetPreferences`, `AgentModels`, and `AgentToolExecutor` (8 app-control tools)
- **Youssef** — `GeminiLlmClient` (REST function calling), `LocalFallbackLlmClient`, multi-step `ExpenseAgentEngine` (ReAct loop + safety guard), `AgentViewModel`, and `ExpenseViewModel` JSON/budget updates
- **Ashraf** — Compose `AgentScreen`, `AgentStepCard`, destructive-action confirmation banner, dynamic `SpendingBanner` budget, `ExpenseScreen` AI & JSON export actions, and `MainActivity` wiring
- **Moaaz** — Outside Flutter project (`flutter_companion/`): Material 3 Expenses, Analytics, Android JSON Sync, and `flutter_test` suite
- **Shalaby** — Stretch goal tests: JUnit + Mockito unit tests (`ExpenseRepositoryTest`, `AgentToolExecutorTest`, `ExpenseAgentEngineTest`) and Espresso + Compose UI instrumented tests (`ExpenseDetailActivityEspressoTest`, `ExpenseScreenComposeTest`)
- **Gamil** — Phase 2 `README.md`, updated 2-page ACM `abstract/abstract.tex`, `.docx`, and `.pdf`

## Run & Test
- **Android App**: Open the repository root in Android Studio (Koala or newer), sync Gradle, and run (`minSdk 24`).
- **Agentic AI Mode**: Tap **AI Agent** in the top bar (or **Ask Agent** FAB). Leave the Gemini API key blank for the built-in Smart Offline Agent, or add a Gemini API key in Settings for live `gemini-2.5-flash` function calling.
- **Android Unit Tests (JUnit + Mockito)**:
  ```bash
  ./gradlew testDebugUnitTest
  ```
- **Android Instrumented Tests (Espresso + Compose UI)**:
  ```bash
  ./gradlew connectedDebugAndroidTest
  ```
- **Flutter Outside Project**:
  ```bash
  cd flutter_companion
  flutter pub get
  flutter test
  flutter run
  ```

## Phase 2 Rubric Map
| Category | Weight | Where |
|---|---|---|
| Agentic Support (LLM with app control) | 7% | `agent/AgentToolExecutor.kt` (8 tools: CRUD, budget update, XML detail navigation, Flutter JSON export), `agent/LlmClient.kt` (Gemini `functionDeclarations` + offline planner), `agent/ExpenseAgentEngine.kt` (multi-step ReAct loop + confirmation gate), `ui/AgentViewModel.kt`, `ui/screens/AgentScreen.kt` |
| Flutter (outside project) | 4% | `flutter_companion/` (`pubspec.yaml`, `lib/models/expense.dart`, `lib/services/expense_store.dart`, `lib/screens/*`, `test/expense_store_test.dart`) with compatible JSON sync schema |
| Stretch (JUnit + Mockito / Espresso) | 4% | `app/src/test/...` (`ExpenseRepositoryTest.kt`, `AgentToolExecutorTest.kt`, `ExpenseAgentEngineTest.kt`) + `app/src/androidTest/...` (`ExpenseDetailActivityEspressoTest.kt`, `ExpenseScreenComposeTest.kt`) |
| Contribution Evidence | 1% | Separate feature branches & PRs from all 6 team members |
| 2-Page ACM Abstract | Phase 1/2 | `abstract/abstract.tex`, `abstract/ExpenseTracker_Abstract.docx`, `abstract/ExpenseTracker_Abstract.pdf` |
