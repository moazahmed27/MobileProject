package com.example.expensetracker.ui.detail

import android.content.Intent
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.closeSoftKeyboard
import androidx.test.espresso.action.ViewActions.replaceText
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.hasErrorText
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.expensetracker.R
import com.example.expensetracker.data.AppDatabase
import com.example.expensetracker.data.Expense
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExpenseDetailActivityEspressoTest {

    private var seededId: Int = -1

    @Before
    fun seedExpense() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val dao = AppDatabase.get(context).expenseDao()
        seededId = dao.insert(
            Expense(
                title = "Espresso Coffee",
                amount = 85.0,
                category = "Food",
                note = "Seeded for UI test"
            )
        ).toInt()
    }

    @Test
    fun displaysSeededExpenseAndShowsValidationErrorOnEmptyTitle() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val intent = Intent(context, ExpenseDetailActivity::class.java)
            .putExtra(ExpenseDetailActivity.EXTRA_ID, seededId)

        ActivityScenario.launch<ExpenseDetailActivity>(intent).use {
            onView(withId(R.id.etTitle)).check(matches(isDisplayed()))
            onView(withId(R.id.etTitle)).check(matches(withText("Espresso Coffee")))

            onView(withId(R.id.etTitle)).perform(replaceText(""), closeSoftKeyboard())
            onView(withId(R.id.btnSave)).perform(click())

            onView(withId(R.id.etTitle)).check(matches(hasErrorText("Title is required")))
        }
    }
}
