package com.example.expensetracker.data

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class ExpenseRepositoryTest {

    private lateinit var dao: ExpenseDao
    private lateinit var repository: ExpenseRepository

    @Before
    fun setUp() {
        dao = mock()
        repository = ExpenseRepository(dao)
    }

    @Test
    fun observeAll_delegatesToDaoFlow() = runTest {
        val sample = listOf(
            Expense(id = 1, title = "Lunch", amount = 120.0, category = "Food"),
            Expense(id = 2, title = "Metro", amount = 20.0, category = "Transport")
        )
        whenever(dao.observeAll()).thenReturn(flowOf(sample))

        val result = repository.observeAll().first()

        assertEquals(2, result.size)
        assertEquals("Lunch", result[0].title)
        verify(dao).observeAll()
    }

    @Test
    fun insertAndUpdate_forwardCallsToDao() = runTest {
        val item = Expense(id = 3, title = "Notebook", amount = 55.0, category = "Study")
        whenever(dao.insert(item)).thenReturn(3L)

        val insertedId = repository.insert(item)
        repository.update(item.copy(amount = 65.0))

        assertEquals(3L, insertedId)
        verify(dao).insert(item)
        verify(dao).update(item.copy(amount = 65.0))
    }

    @Test
    fun deleteByIdAndGetById_returnExpectedValues() = runTest {
        whenever(dao.getById(99)).thenReturn(null)
        whenever(dao.deleteById(4)).thenReturn(1)

        assertNull(repository.getById(99))
        assertEquals(1, repository.deleteById(4))
        verify(dao).getById(99)
        verify(dao).deleteById(4)
    }
}
