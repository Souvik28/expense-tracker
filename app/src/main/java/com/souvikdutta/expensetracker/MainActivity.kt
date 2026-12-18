package com.souvikdutta.expensetracker

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.compose.rememberNavController
import com.souvikdutta.expensetracker.ui.add.AddExpenseScreen
import com.souvikdutta.expensetracker.ui.dashboard.MonthDashboardScreen
import com.souvikdutta.expensetracker.ui.home.ExpenseListScreen
import com.souvikdutta.expensetracker.ui.income.AddIncomeScreen
import com.souvikdutta.expensetracker.ui.invoice.ImportScreen
import com.souvikdutta.expensetracker.ui.invoice.SharedInvoice
import com.souvikdutta.expensetracker.ui.invoice.SharedInvoiceInbox
import com.souvikdutta.expensetracker.ui.manage.ManageScreen
import com.souvikdutta.expensetracker.ui.navigation.AppNavHost
import com.souvikdutta.expensetracker.ui.navigation.Routes
import com.souvikdutta.expensetracker.ui.review.ReviewScreen
import com.souvikdutta.expensetracker.ui.theme.ExpenseTrackerTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var inbox: SharedInvoiceInbox

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) receiveShare(intent)
        setContent {
            ExpenseTrackerTheme {
                val nav = rememberNavController()
                val shared by inbox.pending.collectAsState()
                // A link or PDF shared from another app opens the import screen (smart-split requirements 3.1, 4.1).
                LaunchedEffect(shared) {
                    if (shared != null && nav.currentDestination?.route != Routes.IMPORT) nav.navigate(Routes.IMPORT)
                }
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                    AppNavHost(
                        navController = nav,
                        home = { n ->
                            ExpenseListScreen(
                                onAdd = { n.navigate(Routes.add()) },
                                onEdit = { id -> n.navigate(Routes.add(id)) },
                                onAddIncome = { n.navigate(Routes.income()) },
                                onDashboard = { month -> n.navigate(Routes.dashboard(month)) },
                                onEditIncome = { id -> n.navigate(Routes.income(id)) },
                                onReview = { n.navigate(Routes.REVIEW) },
                                onManage = { n.navigate(Routes.MANAGE) },
                                onImport = { n.navigate(Routes.IMPORT) },
                            )
                        },
                        add = { n, _ -> AddExpenseScreen(onClose = { n.popBackStack() }) },
                        review = { n -> ReviewScreen(onBack = { n.popBackStack() }, onOpen = { id -> n.navigate(Routes.add(id)) }) },
                        manage = { n -> ManageScreen(onBack = { n.popBackStack() }, onLegal = { n.navigate(Routes.LEGAL) }) },
                        import = { n -> ImportScreen(onBack = { n.popBackStack() }) },
                        income = { n, _ -> AddIncomeScreen(onClose = { n.popBackStack() }) },
                        dashboard = { n -> MonthDashboardScreen(onBack = { n.popBackStack() }) },
                        legal = { n -> com.souvikdutta.expensetracker.ui.legal.LegalScreen(onBack = { n.popBackStack() }) },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        receiveShare(intent)
    }

    private fun receiveShare(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND) return
        val stream: Uri? = if (Build.VERSION.SDK_INT >= 33) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION") intent.getParcelableExtra(Intent.EXTRA_STREAM)
        }
        val text = intent.getStringExtra(Intent.EXTRA_TEXT)
        inbox.pending.value = when {
            stream != null -> SharedInvoice.File(stream)
            !text.isNullOrBlank() -> SharedInvoice.Text(text)
            else -> null
        }
    }
}
