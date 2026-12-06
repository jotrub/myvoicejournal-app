package com.myvoicejournal.app

import android.content.Context

object Prefs {
    private const val STORE = "settings"

    fun copyEnabled(context: Context): Boolean =
        context.getSharedPreferences(STORE, Context.MODE_PRIVATE).getBoolean("copy_to_clipboard", true)

    fun setCopyEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(STORE, Context.MODE_PRIVATE)
            .edit().putBoolean("copy_to_clipboard", enabled).apply()
    }

    fun journalEnabled(context: Context): Boolean =
        context.getSharedPreferences(STORE, Context.MODE_PRIVATE).getBoolean("save_to_journal", true)

    fun setJournalEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(STORE, Context.MODE_PRIVATE)
            .edit().putBoolean("save_to_journal", enabled).apply()
    }
}
