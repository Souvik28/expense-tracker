package com.souvikdutta.expensetracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.foundation.background
import com.souvikdutta.expensetracker.ui.navigation.AppNavHost
import com.souvikdutta.expensetracker.ui.navigation.Routes
import com.souvikdutta.expensetracker.ui.add.AddExpenseScreen
import com.souvikdutta.expensetracker.ui.home.ExpenseListScreen
import com.souvikdutta.expensetracker.ui.theme.ExpenseTrackerTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ExpenseTrackerTheme {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                    AppNavHost(
                        home = { nav ->
                            ExpenseListScreen(
                                onAdd = { nav.navigate(Routes.add()) },
                                onEdit = { id -> nav.navigate(Routes.add(id)) },
                                onReview = { nav.navigate(Routes.REVIEW) },
                                onManage = { nav.navigate(Routes.MANAGE) },
                            )
                        },
                        add = { nav, _ -> AddExpenseScreen(onClose = { nav.popBackStack() }) },
                        review = { nav -> com.souvikdutta.expensetracker.ui.review.ReviewScreen(onBack = { nav.popBackStack() }, onOpen = { id -> nav.navigate(Routes.add(id)) }) },
                        manage = { nav -> com.souvikdutta.expensetracker.ui.manage.ManageScreen(onBack = { nav.popBackStack() }) },
                    )
                }
            }
        }
    }
}
