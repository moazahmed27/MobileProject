import 'package:material_ui/material_ui.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:expense_tracker_flutter/main.dart';
import 'package:expense_tracker_flutter/services/expense_store.dart';

void main() {
  group('ExpenseStore unit tests', () {
    test('add, filter, and delete expenses updates totalSpent', () {
      final store = ExpenseStore();
      store.addExpense(title: 'Lunch', amount: 120.0, category: 'Food');
      store.addExpense(title: 'Uber', amount: 80.0, category: 'Transport');

      expect(store.allExpenses.length, 2);
      expect(store.totalSpent, 200.0);

      store.setSelectedCategory('Food');
      expect(store.filteredExpenses.length, 1);
      expect(store.filteredExpenses.first.title, 'Lunch');

      store.deleteExpense(store.allExpenses.first.id);
      expect(store.allExpenses.length, 1);
    });

    test('importBundleJson parses Android-exported JSON schema', () {
      final store = ExpenseStore();
      const androidJson = '''
      {
        "schemaVersion": 1,
        "monthlyBudget": 6500.0,
        "expenses": [
          {"id": 10, "title": "Textbook", "amount": 250.0, "category": "Study", "note": "AI", "date": 1700000000}
        ]
      }
      ''';

      final imported = store.importBundleJson(androidJson);
      expect(imported, 1);
      expect(store.monthlyBudget, 6500.0);
      expect(store.allExpenses.first.title, 'Textbook');
      expect(store.exportBundleJson().contains('Textbook'), isTrue);
    });
  });

  testWidgets('ExpenseCompanionApp renders empty state and adds sample data', (tester) async {
    final store = ExpenseStore();
    await tester.pumpWidget(ExpenseCompanionApp(store: store));

    expect(find.text('Expense Companion (Flutter)'), findsOneWidget);
    expect(find.textContaining('No expenses yet'), findsOneWidget);

    await tester.tap(find.byIcon(Icons.playlist_add_check));
    await tester.pumpAndSettle();

    expect(find.text('Campus Lunch'), findsOneWidget);
    expect(find.text('Uber to FCIS'), findsOneWidget);
  });
}
