import 'package:material_ui/material_ui.dart';
import 'screens/analytics_screen.dart';
import 'screens/home_screen.dart';
import 'screens/sync_screen.dart';
import 'services/expense_store.dart';

void main() {
  runApp(const ExpenseCompanionApp());
}

class ExpenseCompanionApp extends StatefulWidget {
  final ExpenseStore? store;

  const ExpenseCompanionApp({super.key, this.store});

  @override
  State<ExpenseCompanionApp> createState() => _ExpenseCompanionAppState();
}

class _ExpenseCompanionAppState extends State<ExpenseCompanionApp> {
  late final ExpenseStore _store = widget.store ?? ExpenseStore();
  int _tabIndex = 0;

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: 'Expense Tracker Flutter Companion',
      theme: ThemeData(
        colorSchemeSeed: Colors.deepPurple,
        useMaterial3: true,
      ),
      home: AnimatedBuilder(
        animation: _store,
        builder: (context, _) {
          final pages = [
            HomeScreen(store: _store),
            AnalyticsScreen(store: _store),
            SyncScreen(store: _store),
          ];
          return Scaffold(
            body: pages[_tabIndex],
            bottomNavigationBar: NavigationBar(
              selectedIndex: _tabIndex,
              onDestinationSelected: (idx) => setState(() => _tabIndex = idx),
              destinations: const [
                NavigationDestination(icon: Icon(Icons.list_alt), label: 'Expenses'),
                NavigationDestination(icon: Icon(Icons.bar_chart), label: 'Analytics'),
                NavigationDestination(icon: Icon(Icons.sync), label: 'Android Sync'),
              ],
            ),
          );
        },
      ),
    );
  }
}
