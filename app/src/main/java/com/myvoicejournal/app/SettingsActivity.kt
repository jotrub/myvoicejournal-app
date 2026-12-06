package com.myvoicejournal.app

import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.materialswitch.MaterialSwitch

class SettingsActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        val copySwitch = findViewById<MaterialSwitch>(R.id.prefCopy)
        val journalSwitch = findViewById<MaterialSwitch>(R.id.prefJournal)

        copySwitch.isChecked = Prefs.copyEnabled(this)
        journalSwitch.isChecked = Prefs.journalEnabled(this)

        copySwitch.setOnCheckedChangeListener { _, checked ->
            Prefs.setCopyEnabled(this, checked)
            findViewById<TextView>(R.id.prefCopySummary).setText(
                if (checked) R.string.pref_on else R.string.pref_off
            )
        }
        journalSwitch.setOnCheckedChangeListener { _, checked ->
            Prefs.setJournalEnabled(this, checked)
            findViewById<TextView>(R.id.prefJournalSummary).setText(
                if (checked) R.string.pref_on else R.string.pref_off
            )
        }
    }
}
