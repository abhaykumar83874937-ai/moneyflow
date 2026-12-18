package com.pushkar.moneyflow

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.pushkar.moneyflow.data.MoneyFlowDatabase
import com.pushkar.moneyflow.data.MoneyFlowRepository
import com.pushkar.moneyflow.monetization.AdMobInitializer
import com.pushkar.moneyflow.ui.MoneyFlowApp
import com.pushkar.moneyflow.util.MoneyFlowNotificationHelper
import com.pushkar.moneyflow.viewmodel.MoneyFlowViewModel
import com.pushkar.moneyflow.viewmodel.MoneyFlowViewModelFactory

class MainActivity : ComponentActivity() {

    private val repository by lazy {
        val db = MoneyFlowDatabase.getInstance(applicationContext)
        MoneyFlowRepository(db.moneyFlowDao())
    }

    private val notificationHelper by lazy {
        MoneyFlowNotificationHelper(applicationContext)
    }

    private val viewModel: MoneyFlowViewModel by viewModels {
        MoneyFlowViewModelFactory(repository, notificationHelper)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Initialize Google Mobile Ads SDK once during application startup safely
        AdMobInitializer.initializeOnce(applicationContext)
        enableEdgeToEdge()
        setContent {
            MoneyFlowApp(viewModel = viewModel)
        }
    }
}
