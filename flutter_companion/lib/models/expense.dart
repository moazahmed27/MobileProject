class ExpenseCategories {
  static const List<String> all = [
    'Food',
    'Transport',
    'Study',
    'Shopping',
    'Other',
  ];

  static const double defaultMonthlyBudget = 5000.0;

  static String normalize(String raw) {
    final trimmed = raw.trim().toLowerCase();
    for (final cat in all) {
      if (cat.toLowerCase() == trimmed) return cat;
    }
    return 'Other';
  }
}

class ExpenseItem {
  final int id;
  final String title;
  final double amount;
  final String category;
  final String note;
  final int dateMillis;

  const ExpenseItem({
    required this.id,
    required this.title,
    required this.amount,
    required this.category,
    this.note = '',
    required this.dateMillis,
  });

  ExpenseItem copyWith({
    int? id,
    String? title,
    double? amount,
    String? category,
    String? note,
    int? dateMillis,
  }) {
    return ExpenseItem(
      id: id ?? this.id,
      title: title ?? this.title,
      amount: amount ?? this.amount,
      category: category ?? this.category,
      note: note ?? this.note,
      dateMillis: dateMillis ?? this.dateMillis,
    );
  }

  Map<String, dynamic> toJson() => {
        'id': id,
        'title': title,
        'amount': amount,
        'category': category,
        'note': note,
        'date': dateMillis,
      };

  factory ExpenseItem.fromJson(Map<String, dynamic> json) {
    return ExpenseItem(
      id: (json['id'] as num?)?.toInt() ?? 0,
      title: (json['title'] as String?)?.trim() ?? 'Untitled',
      amount: (json['amount'] as num?)?.toDouble() ?? 0.0,
      category: ExpenseCategories.normalize(
        (json['category'] as String?) ?? 'Other',
      ),
      note: (json['note'] as String?) ?? '',
      dateMillis: (json['date'] as num?)?.toInt() ??
          DateTime.now().millisecondsSinceEpoch,
    );
  }
}
