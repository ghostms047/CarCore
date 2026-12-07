package com.carcore.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Bounded in-memory event log shown by the diagnostics screen. */
object EventLog {
    private const val CAPACITY = 120

    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)
    private val _entries = MutableStateFlow<List<String>>(emptyList())
    val entries: StateFlow<List<String>> = _entries.asStateFlow()

    fun add(message: String) {
        val stamp = timeFormat.format(Date())
        _entries.update { current ->
            (listOf("$stamp  $message") + current).take(CAPACITY)
        }
    }

    fun clear() {
        _entries.value = emptyList()
    }
}
