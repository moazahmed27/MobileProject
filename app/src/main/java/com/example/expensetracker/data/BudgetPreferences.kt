package com.example.expensetracker.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Abstraction over user budget & AI agent configuration so unit tests can mock it cleanly. */
interface BudgetConfigStore {
    val monthlyBudgetFlow: StateFlow<Double>
    fun getMonthlyBudget(): Double
    fun setMonthlyBudget(amount: Double)
    fun getApiKey(): String
    fun setApiKey(key: String)
    fun isConfirmDestructiveEnabled(): Boolean
    fun setConfirmDestructiveEnabled(enabled: Boolean)
}

class BudgetPreferences(context: Context) : BudgetConfigStore {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val _monthlyBudget = MutableStateFlow(getMonthlyBudget())
    override val monthlyBudgetFlow: StateFlow<Double> = _monthlyBudget.asStateFlow()

    private val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == KEY_MONTHLY_BUDGET) {
            _monthlyBudget.value = getMonthlyBudget()
        }
    }

    init {
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    override fun getMonthlyBudget(): Double {
        val raw = prefs.getFloat(KEY_MONTHLY_BUDGET, Categories.MONTHLY_BUDGET.toFloat())
        return raw.toDouble().takeIf { it > 0.0 } ?: Categories.MONTHLY_BUDGET
    }

    override fun setMonthlyBudget(amount: Double) {
        val safeAmount = amount.coerceAtLeast(1.0)
        prefs.edit().putFloat(KEY_MONTHLY_BUDGET, safeAmount.toFloat()).apply()
        _monthlyBudget.value = safeAmount
    }

    override fun getApiKey(): String = prefs.getString(KEY_GEMINI_API_KEY, "") ?: ""

    override fun setApiKey(key: String) {
        prefs.edit().putString(KEY_GEMINI_API_KEY, key.trim()).apply()
    }

    override fun isConfirmDestructiveEnabled(): Boolean =
        prefs.getBoolean(KEY_CONFIRM_DESTRUCTIVE, true)

    override fun setConfirmDestructiveEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_CONFIRM_DESTRUCTIVE, enabled).apply()
    }

    companion object {
        private const val PREFS_NAME = "expense_tracker_phase2_prefs"
        private const val KEY_MONTHLY_BUDGET = "monthly_budget"
        private const val KEY_GEMINI_API_KEY = "gemini_api_key"
        private const val KEY_CONFIRM_DESTRUCTIVE = "confirm_destructive"
    }
}
