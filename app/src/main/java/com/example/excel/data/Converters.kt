package com.example.excel.data

import androidx.room.TypeConverter
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.example.excel.DebtEntry
import com.example.excel.PaymentEntry

class Converters {
    private val gson = Gson()

    @TypeConverter
    fun fromDebtEntryList(value: List<DebtEntry>): String {
        val type = object : TypeToken<List<DebtEntry>>() {}.type
        return gson.toJson(value, type)
    }

    @TypeConverter
    fun toDebtEntryList(value: String): List<DebtEntry> {
        val type = object : TypeToken<List<DebtEntry>>() {}.type
        return gson.fromJson(value, type)
    }

    @TypeConverter
    fun fromPaymentEntryList(value: List<PaymentEntry>): String {
        val type = object : TypeToken<List<PaymentEntry>>() {}.type
        return gson.toJson(value, type)
    }

    @TypeConverter
    fun toPaymentEntryList(value: String): List<PaymentEntry> {
        val type = object : TypeToken<List<PaymentEntry>>() {}.type
        return gson.fromJson(value, type)
    }

    @TypeConverter
    fun fromStringList(value: List<String>): String {
        val type = object : TypeToken<List<String>>() {}.type
        return gson.toJson(value, type)
    }

    @TypeConverter
    fun toStringList(value: String): List<String> {
        val type = object : TypeToken<List<String>>() {}.type
        return gson.fromJson(value, type)
    }
}