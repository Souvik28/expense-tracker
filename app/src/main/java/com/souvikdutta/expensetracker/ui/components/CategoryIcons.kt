package com.souvikdutta.expensetracker.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.ui.graphics.vector.ImageVector

/** Icons for the default category groups. Groups the user creates get [Icons.Rounded.Category]. */
object CategoryIcons {
    private val byGroup: Map<String, ImageVector> = mapOf(
        "Food and groceries" to Icons.Rounded.ShoppingCart,
        "Housing and utilities" to Icons.Rounded.Home,
        "Loans and EMI" to Icons.Rounded.CreditCard,
        "Transport" to Icons.Rounded.DirectionsCar,
        "Health and fitness" to Icons.Rounded.FitnessCenter,
        "Education and learning" to Icons.Rounded.School,
        "Hobbies, arts and weekend" to Icons.Rounded.Palette,
        "Entertainment and subscriptions" to Icons.Rounded.LiveTv,
        "Shopping" to Icons.Rounded.ShoppingBag,
        "Family and social" to Icons.Rounded.FamilyRestroom,
        "Insurance and taxes" to Icons.Rounded.Shield,
        "Investments" to Icons.Rounded.Savings,
        "Delivery and fees" to Icons.Rounded.Receipt,
        "Other" to Icons.Rounded.MoreHoriz,
    )

    fun forGroup(name: String?): ImageVector = byGroup[name] ?: Icons.Rounded.Category
}
