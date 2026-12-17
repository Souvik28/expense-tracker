package com.souvikdutta.expensetracker

import android.app.Application
import com.souvikdutta.expensetracker.data.seed.CategorySeeder
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class ExpenseTrackerApp : Application() {

    @Inject lateinit var seeder: CategorySeeder

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        // Defaults load once on first launch. Screens observe Flows, so they update when this finishes.
        appScope.launch { seeder.seedIfNeeded() }
    }
}
