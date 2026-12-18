import 'dart:convert';
import 'package:flutter/foundation.dart';
import '../models/expense.dart';

class ExpenseStore extends ChangeNotifier {
  final List<ExpenseItem> _expenses = [];
  double _monthlyBudget = ExpenseCategories.defaultMonthlyBudget;
  String? _selectedCategory;
  int _nextId = 1;

  List<ExpenseItem> get allExpenses => List.unmodifiable(_expenses);

  List<ExpenseItem> get filteredExpenses {
    final cat = _selectedCategory;
    if (cat == null) return allExpenses;
    return _expenses.where((e) => e.category == cat).toList(growable: false);
  }

  double get monthlyBudget => _monthlyBudget;
  String? get selectedCategory => _selectedCategory;

  double get totalSpent =>
      _expenses.fold(0.0, (sum, item) => sum + item.amount);

  double get remainingBudget => _monthlyBudget - totalSpent;

  double get budgetProgress =>
      _monthlyBudget <= 0 ? 0.0 : (totalSpent / _monthlyBudget).clamp(0.0, 1.0);

  Map<String, double> get totalsByCategory {
    final map = <String, double>{for (final cat in ExpenseCategories.all) cat: 0.0};
    for (final item in _expenses) {
      map[item.category] = (map[item.category] ?? 0.0) + item.amount;
    }
    return map;
  }

  void setSelectedCategory(String? category) {
    _selectedCategory = category;
    notifyListeners();
  }

  void setMonthlyBudget(double budget) {
    if (budget <= 0) return;
    _monthlyBudget = budget;
    notifyListeners();
  }

  void addExpense({
    required String title,
    required double amount,
    required String category,
    String note = '',
  }) {
    if (title.trim().isEmpty || amount <= 0) return;
    _expenses.insert(
      0,
      ExpenseItem(
        id: _nextId++,
        title: title.trim(),
        amount: amount,
        category: ExpenseCategories.normalize(category),
        note: note.trim(),
        dateMillis: DateTime.now().millisecondsSinceEpoch,
      ),
    );
    notifyListeners();
  }

  void updateExpense(ExpenseItem updated) {
    final idx = _expenses.indexWhere((e) => e.id == updated.id);
    if (idx == -1) return;
    _expenses[idx] = updated;
    notifyListeners();
  }

  void deleteExpense(int id) {
    _expenses.removeWhere((e) => e.id == id);
    notifyListeners();
  }

  /// Produces JSON compatible with Android's AgentToolExecutor.exportExpensesBundleJson.
  String exportBundleJson() {
    final payload = {
      'schemaVersion': 1,
      'monthlyBudget': _monthlyBudget,
      'expenses': _expenses.map((e) => e.toJson()).toList(),
    };
    return const JsonEncoder.withIndent('  ').convert(payload);
  }

  /// Imports JSON exported from the Android Expense Tracker app.
  int importBundleJson(String rawJson) {
    final decoded = jsonDecode(rawJson);
    if (decoded is! Map<String, dynamic>) {
      throw const FormatException('Expected JSON object at root');
    }

    final budget = (decoded['monthlyBudget'] as num?)?.toDouble();
    if (budget != null && budget > 0) {
      _monthlyBudget = budget;
    }

    final rawList = decoded['expenses'];
    if (rawList is! List) {
      throw const FormatException('Missing expenses array');
    }

    _expenses.clear();
    var maxId = 0;
    for (final entry in rawList) {
      if (entry is Map<String, dynamic>) {
        final item = ExpenseItem.fromJson(entry);
        if (item.amount > 0 && item.title.isNotEmpty) {
          _expenses.add(item);
          if (item.id > maxId) maxId = item.id;
        }
      }
    }
    _nextId = maxId + 1;
    notifyListeners();
    return _expenses.length;
  }

  void loadDemoData() {
    _expenses
      ..clear()
      ..addAll([
        ExpenseItem(
          id: 1,
          title: 'Campus Lunch',
          amount: 145.0,
          category: 'Food',
          note: 'Koshary + juice',
          dateMillis: DateTime.now().millisecondsSinceEpoch,
        ),
        ExpenseItem(
          id: 2,
          title: 'Uber to FCIS',
          amount: 95.0,
          category: 'Transport',
          note: 'Morning lecture',
          dateMillis: DateTime.now().millisecondsSinceEpoch - 3600000,
        ),
        ExpenseItem(
          id: 3,
          title: 'Algorithms Notes Print',
          amount: 120.0,
          category: 'Study',
          note: 'Week 8 slides',
          dateMillis: DateTime.now().millisecondsSinceEpoch - 7200000,
        ),
      ]);
    _nextId = 4;
    notifyListeners();
  }
}
