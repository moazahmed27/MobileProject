# Expense Tracker — Flutter Companion (Outside Project)

Standalone Flutter Material 3 application complementing the native Kotlin/Compose/XML Android Expense Tracker (`FNI-421 Phase 2`).

## Features
- **Expenses Tab**: Budget progress banner, category chips, CRUD modal dialog with validation.
- **Analytics Tab**: Budget health summary and per-category spending breakdown.
- **Android Sync Tab**: Import and export JSON bundles matching the Android app's `exportExpensesBundleJson` schema (`schemaVersion`, `monthlyBudget`, `expenses`).

## Run & Test
```bash
cd flutter_companion
flutter pub get
flutter test
flutter run
```
