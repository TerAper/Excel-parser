// File: MainActivity.kt
package com.example.excel

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.core.view.WindowCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.excel.ui.MainScreen
import com.example.excel.ui.theme.ExcelTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels {
        object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                // Read saved language preference here
                val sharedPrefs = applicationContext.getSharedPreferences("Settings", MODE_PRIVATE)
                val savedLanguageCode = sharedPrefs.getString("app_language", "en") ?: "en"
                return MainViewModel(applicationContext, savedLanguageCode) as T
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val sharedPrefs = getSharedPreferences("Settings", MODE_PRIVATE)
        val savedLanguage = sharedPrefs.getString("app_language", "en")

        if (savedLanguage != null) {
            setLocale(this, savedLanguage)
        }

        super.onCreate(savedInstanceState)

        // Allow drawing behind system bars
        WindowCompat.setDecorFitsSystemWindows(window, false)

        setContent {
            ExcelTheme {
                MainScreen(viewModel = viewModel)
            }
        }
    }
}