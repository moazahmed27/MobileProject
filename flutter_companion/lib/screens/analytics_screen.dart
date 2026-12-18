import 'package:material_ui/material_ui.dart';
import '../services/expense_store.dart';

class AnalyticsScreen extends StatelessWidget {
  final ExpenseStore store;

  const AnalyticsScreen({super.key, required this.store});

  @override
  Widget build(BuildContext context) {
    final totals = store.totalsByCategory;
    final totalSpent = store.totalSpent;

    return Scaffold(
      appBar: AppBar(title: const Text('Spending Analytics')),
      body: ListView(
        padding: const EdgeInsets.all(16),
        children: [
          Card(
            child: Padding(
              padding: const EdgeInsets.all(16),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(
                    'Budget Health',
                    style: Theme.of(context).textTheme.titleMedium,
                  ),
                  const SizedBox(height: 8),
                  Text('Spent: ${totalSpent.toStringAsFixed(2)} EGP'),
                  Text('Budget: ${store.monthlyBudget.toStringAsFixed(0)} EGP'),
                  Text('Remaining: ${store.remainingBudget.toStringAsFixed(2)} EGP'),
                ],
              ),
            ),
          ),
          const SizedBox(height: 16),
          Text(
            'Category Breakdown',
            style: Theme.of(context).textTheme.titleMedium,
          ),
          const SizedBox(height: 8),
          for (final entry in totals.entries) ...[
            Padding(
              padding: const EdgeInsets.symmetric(vertical: 6),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Row(
                    mainAxisAlignment: MainAxisAlignment.spaceBetween,
                    children: [
                      Text(entry.key),
                      Text('${entry.value.toStringAsFixed(2)} EGP'),
                    ],
                  ),
                  const SizedBox(height: 4),
                  LinearProgressIndicator(
                    value: totalSpent <= 0 ? 0.0 : (entry.value / totalSpent).clamp(0.0, 1.0),
                  ),
                ],
              ),
            ),
          ],
        ],
      ),
    );
  }
}
