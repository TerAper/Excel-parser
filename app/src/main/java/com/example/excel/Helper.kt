@file:Suppress("DEPRECATION")

package com.example.excel
import android.content.Context
import java.util.Locale

fun setLocale(context: Context, languageCode: String) {
    // Use Locale.forLanguageTag() instead of the deprecated constructor
    val locale = Locale.forLanguageTag(languageCode)
    Locale.setDefault(locale)

    val resources = context.resources
    val config = resources.configuration
    config.setLocale(locale)

    resources.updateConfiguration(config, resources.displayMetrics)
}
fun saveLanguagePreference(context: Context, languageCode: String) {
    val sharedPrefs = context.getSharedPreferences("Settings", Context.MODE_PRIVATE)
    // This line writes the languageCode to the SharedPreferences file
    sharedPrefs.edit().putString("app_language", languageCode).apply()
}