import 'package:material_ui/material_ui.dart';
import '../models/expense.dart';
import '../services/expense_store.dart';

class HomeScreen extends StatelessWidget {
  final ExpenseStore store;

  const HomeScreen({super.key, required this.store});

  @override
  Widget build(BuildContext context) {
    final expenses = store.filteredExpenses;

    return Scaffold(
      appBar: AppBar(
        title: const Text('Expense Companion (Flutter)'),
        actions: [
          IconButton(
            tooltip: 'Load sample expenses',
            icon: const Icon(Icons.playlist_add_check),
            onPressed: store.loadDemoData,
          ),
        ],
      ),
      body: Column(
        children: [
          _BudgetBanner(store: store),
          _CategoryFilterBar(store: store),
          Expanded(
            child: expenses.isEmpty
                ? const Center(
                    child: Padding(
                      padding: EdgeInsets.all(24),
                      child: Text(
                        'No expenses yet. Tap + to add one or import JSON from Android.',
                        textAlign: TextAlign.center,
                      ),
                    ),
                  )
                : ListView.separated(
                    padding: const EdgeInsets.all(16),
                    itemCount: expenses.length,
                    separatorBuilder: (_, __) => const SizedBox(height: 8),
                    itemBuilder: (context, index) {
                      final expense = expenses[index];
                      return Card(
                        child: ListTile(
                          title: Text(expense.title),
                          subtitle: Text(
                            expense.note.isEmpty
                                ? expense.category
                                : '${expense.category} • ${expense.note}',
                          ),
                          trailing: Row(
                            mainAxisSize: MainAxisSize.min,
                            children: [
                              Text(
                                '${expense.amount.toStringAsFixed(2)} EGP',
                                style: Theme.of(context).textTheme.titleSmall,
                              ),
                              IconButton(
                                icon: const Icon(Icons.delete_outline),
                                onPressed: () => store.deleteExpense(expense.id),
                              ),
                            ],
                          ),
                          onTap: () => _showExpenseDialog(context, existing: expense),
                        ),
                      );
                    },
                  ),
          ),
        ],
      ),
      floatingActionButton: FloatingActionButton(
        onPressed: () => _showExpenseDialog(context),
        child: const Icon(Icons.add),
      ),
    );
  }

  Future<void> _showExpenseDialog(BuildContext context, {ExpenseItem? existing}) async {
    final titleController = TextEditingController(text: existing?.title ?? '');
    final amountController = TextEditingController(
      text: existing != null ? existing.amount.toString() : '',
    );
    final noteController = TextEditingController(text: existing?.note ?? '');
    var category = existing?.category ?? ExpenseCategories.all.first;
    String? errorText;

    await showDialog<void>(
      context: context,
      builder: (dialogContext) => StatefulBuilder(
        builder: (context, setState) => AlertDialog(
          title: Text(existing == null ? 'Add Expense' : 'Edit Expense'),
          content: SingleChildScrollView(
            child: Column(
              mainAxisSize: MainAxisSize.min,
              children: [
                TextField(
                  controller: titleController,
                  decoration: const InputDecoration(labelText: 'Title'),
                ),
                TextField(
                  controller: amountController,
                  keyboardType: const TextInputType.numberWithOptions(decimal: true),
                  decoration: const InputDecoration(labelText: 'Amount (EGP)'),
                ),
                TextField(
                  controller: noteController,
                  decoration: const InputDecoration(labelText: 'Note (optional)'),
                ),
                const SizedBox(height: 12),
                DropdownButtonFormField<String>(
                  initialValue: category,
                  decoration: const InputDecoration(labelText: 'Category'),
                  items: ExpenseCategories.all
                      .map((c) => DropdownMenuItem(value: c, child: Text(c)))
                      .toList(),
                  onChanged: (value) {
                    if (value != null) setState(() => category = value);
                  },
                ),
                if (errorText != null) ...[
                  const SizedBox(height: 8),
                  Text(
                    errorText!,
                    style: TextStyle(color: Theme.of(context).colorScheme.error),
                  ),
                ],
              ],
            ),
          ),
          actions: [
            TextButton(
              onPressed: () => Navigator.pop(dialogContext),
              child: const Text('Cancel'),
            ),
            FilledButton(
              onPressed: () {
                final title = titleController.text.trim();
                final amount = double.tryParse(amountController.text.trim());
                if (title.isEmpty || amount == null || amount <= 0) {
                  setState(() => errorText = 'Enter a valid title and positive amount.');
                  return;
                }
                if (existing == null) {
                  store.addExpense(
                    title: title,
                    amount: amount,
                    category: category,
                    note: noteController.text,
                  );
                } else {
                  store.updateExpense(
                    existing.copyWith(
                      title: title,
                      amount: amount,
                      category: category,
                      note: noteController.text.trim(),
                    ),
                  );
                }
                Navigator.pop(dialogContext);
              },
              child: Text(existing == null ? 'Add' : 'Save'),
            ),
          ],
        ),
      ),
    );
  }
}

class _BudgetBanner extends StatelessWidget {
  final ExpenseStore store;

  const _BudgetBanner({required this.store});

  @override
  Widget build(BuildContext context) {
    final pct = (store.budgetProgress * 100).toStringAsFixed(0);
    return Container(
      width: double.infinity,
      color: Theme.of(context).colorScheme.primaryContainer,
      padding: const EdgeInsets.all(16),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          const Text('Total spent'),
          Text(
            '${store.totalSpent.toStringAsFixed(2)} EGP',
            style: Theme.of(context).textTheme.headlineSmall?.copyWith(
                  fontWeight: FontWeight.bold,
                ),
          ),
          const SizedBox(height: 8),
          LinearProgressIndicator(value: store.budgetProgress),
          const SizedBox(height: 6),
          Text(
            'Monthly budget: ${store.monthlyBudget.toStringAsFixed(0)} EGP ($pct% used)',
            style: Theme.of(context).textTheme.bodySmall,
          ),
        ],
      ),
    );
  }
}

class _CategoryFilterBar extends StatelessWidget {
  final ExpenseStore store;

  const _CategoryFilterBar({required this.store});

  @override
  Widget build(BuildContext context) {
    return SingleChildScrollView(
      scrollDirection: Axis.horizontal,
      padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 8),
      child: Row(
        children: [
          FilterChip(
            label: const Text('All'),
            selected: store.selectedCategory == null,
            onSelected: (_) => store.setSelectedCategory(null),
          ),
          const SizedBox(width: 8),
          for (final category in ExpenseCategories.all) ...[
            FilterChip(
              label: Text(category),
              selected: store.selectedCategory == category,
              onSelected: (_) => store.setSelectedCategory(category),
            ),
            const SizedBox(width: 8),
          ],
        ],
      ),
    );
  }
}
