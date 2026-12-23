package com.angeloapps.tipsbook

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.angeloapps.tipsbook.data.SettingsRepository
import com.angeloapps.tipsbook.data.TipsDatabase
import com.angeloapps.tipsbook.ui.TipsBookApp
import com.angeloapps.tipsbook.ui.TipsBookTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val database = TipsDatabase.get(applicationContext)
        val settingsRepository = SettingsRepository(applicationContext)
        setContent {
            TipsBookTheme {
                TipsBookApp(
                    context = this@MainActivity,
                    dao = database.tipsDao(),
                    settingsRepository = settingsRepository
                )
            }
        }
    }
}
