package com.example.expensetracker.data

import kotlinx.coroutines.flow.Flow

open class ExpenseRepository(private val dao: ExpenseDao) {
    open fun observeAll(): Flow<List<Expense>> = dao.observeAll()

    open suspend fun getAllOnce(): List<Expense> = dao.getAllOnce()

    open suspend fun search(query: String): List<Expense> = dao.search(query)

    open suspend fun getById(id: Int): Expense? = dao.getById(id)

    open suspend fun insert(expense: Expense): Long = dao.insert(expense)

    open suspend fun update(expense: Expense) = dao.update(expense)

    open suspend fun delete(expense: Expense) = dao.delete(expense)

    open suspend fun deleteById(id: Int): Int = dao.deleteById(id)
}
