import 'package:material_ui/material_ui.dart';
import 'package:flutter/services.dart';
import '../services/expense_store.dart';

class SyncScreen extends StatefulWidget {
  final ExpenseStore store;

  const SyncScreen({super.key, required this.store});

  @override
  State<SyncScreen> createState() => _SyncScreenState();
}

class _SyncScreenState extends State<SyncScreen> {
  final _jsonController = TextEditingController();
  String? _status;

  @override
  void dispose() {
    _jsonController.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('Android JSON Sync')),
      body: Padding(
        padding: const EdgeInsets.all(16),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            const Text(
              'Paste JSON exported from the Android Expense Tracker app (Share / AI Agent export) or export current Flutter expenses back.',
            ),
            const SizedBox(height: 12),
            Expanded(
              child: TextField(
                controller: _jsonController,
                maxLines: null,
                expands: true,
                textAlignVertical: TextAlignVertical.top,
                decoration: const InputDecoration(
                  border: OutlineInputBorder(),
                  hintText: '{"schemaVersion":1,"monthlyBudget":5000.0,"expenses":[...]}',
                ),
              ),
            ),
            const SizedBox(height: 12),
            if (_status != null)
              Padding(
                padding: const EdgeInsets.only(bottom: 8),
                child: Text(_status!, style: TextStyle(color: Theme.of(context).colorScheme.primary)),
              ),
            Row(
              children: [
                Expanded(
                  child: FilledButton(
                    onPressed: _importJson,
                    child: const Text('Import JSON'),
                  ),
                ),
                const SizedBox(width: 8),
                Expanded(
                  child: OutlinedButton(
                    onPressed: _exportJson,
                    child: const Text('Export & Copy'),
                  ),
                ),
              ],
            ),
          ],
        ),
      ),
    );
  }

  void _importJson() {
    try {
      final count = widget.store.importBundleJson(_jsonController.text);
      setState(() => _status = 'Imported $count expense(s) from JSON.');
    } catch (e) {
      setState(() => _status = 'Invalid JSON: $e');
    }
  }

  Future<void> _exportJson() async {
    final json = widget.store.exportBundleJson();
    _jsonController.text = json;
    await Clipboard.setData(ClipboardData(text: json));
    if (mounted) {
      setState(() => _status = 'Copied Flutter expense JSON to clipboard.');
    }
  }
}
