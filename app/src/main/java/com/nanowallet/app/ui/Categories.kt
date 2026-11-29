package com.nanowallet.app.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Work
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

data class CategoryInfo(val key: String, val label: String, val icon: ImageVector, val color: Color)

/**
 * One category set for both paths. Keys are the [com.nanowallet.app.ai.Category] names Gemini Nano
 * emits, so manual cash entries land on the same donut slices as parsed bank pushes.
 * GIFTS exists only for manual income (the parser schema is left untouched).
 */
object Categories {
    val GROCERIES = CategoryInfo("GROCERIES", "Groceries", Icons.Filled.ShoppingCart, Color(0xFF43A047))
    val RESTAURANTS = CategoryInfo("RESTAURANTS", "Food & cafés", Icons.Filled.Restaurant, Color(0xFFFB8C00))
    val TRANSPORT = CategoryInfo("TRANSPORT", "Transport", Icons.Filled.DirectionsBus, Color(0xFF1E88E5))
    val SHOPPING = CategoryInfo("SHOPPING", "Shopping", Icons.Filled.ShoppingBag, Color(0xFFD81B60))
    val BILLS = CategoryInfo("BILLS", "Home & bills", Icons.Filled.Home, Color(0xFF8E24AA))
    val ENTERTAINMENT = CategoryInfo("ENTERTAINMENT", "Fun", Icons.Filled.Movie, Color(0xFFF4511E))
    val HEALTH = CategoryInfo("HEALTH", "Health", Icons.Filled.LocalHospital, Color(0xFFE53935))
    val TRAVEL = CategoryInfo("TRAVEL", "Travel", Icons.Filled.Flight, Color(0xFF00ACC1))
    val TRANSFER = CategoryInfo("TRANSFER", "Transfers", Icons.Filled.SwapHoriz, Color(0xFF5E35B1))
    val SALARY = CategoryInfo("SALARY", "Salary", Icons.Filled.Work, Color(0xFF2E7D32))
    val CASHBACK = CategoryInfo("CASHBACK", "Cashback", Icons.Filled.Savings, Color(0xFF00897B))
    val GIFTS = CategoryInfo("GIFTS", "Gifts", Icons.Filled.CardGiftcard, Color(0xFFC0CA33))
    val OTHER = CategoryInfo("OTHER", "Other", Icons.Filled.MoreHoriz, Color(0xFF78909C))

    private val all = listOf(
        GROCERIES, RESTAURANTS, TRANSPORT, SHOPPING, BILLS, ENTERTAINMENT, HEALTH, TRAVEL, TRANSFER,
        SALARY, CASHBACK, GIFTS, OTHER,
    ).associateBy { it.key }

    val expenseChoices = listOf(GROCERIES, RESTAURANTS, TRANSPORT, SHOPPING, BILLS, HEALTH, ENTERTAINMENT, TRAVEL, TRANSFER, OTHER)
    val incomeChoices = listOf(SALARY, TRANSFER, GIFTS, CASHBACK, OTHER)

    fun of(key: String): CategoryInfo = all[key.uppercase()] ?: OTHER
}
