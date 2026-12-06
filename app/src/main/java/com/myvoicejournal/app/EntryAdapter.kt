package com.myvoicejournal.app

import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView

class EntryAdapter(
    private val onCopy: (JournalEntry) -> Unit,
    private val onShare: (JournalEntry) -> Unit,
    private val onDelete: (JournalEntry) -> Unit
) : ListAdapter<JournalEntry, EntryAdapter.EntryViewHolder>(DIFF) {

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<JournalEntry>() {
            override fun areItemsTheSame(a: JournalEntry, b: JournalEntry) = a.id == b.id
            override fun areContentsTheSame(a: JournalEntry, b: JournalEntry) = a == b
        }
    }

    class EntryViewHolder(view: android.view.View) : RecyclerView.ViewHolder(view) {
        val text: TextView = view.findViewById(R.id.entryText)
        val date: TextView = view.findViewById(R.id.entryDate)
        val copy: ImageButton = view.findViewById(R.id.buttonCopy)
        val share: ImageButton = view.findViewById(R.id.buttonShare)
        val delete: ImageButton = view.findViewById(R.id.buttonDelete)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): EntryViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_entry, parent, false)
        return EntryViewHolder(view)
    }

    override fun onBindViewHolder(holder: EntryViewHolder, position: Int) {
        val entry = getItem(position)
        holder.text.text = entry.text
        holder.date.text = buildString {
            append(JournalEntry.formatTimestamp(entry.timestampMs))
            entry.language?.let { append("  ·  ").append(it) }
        }
        holder.copy.setOnClickListener { onCopy(entry) }
        holder.share.setOnClickListener { onShare(entry) }
        holder.delete.setOnClickListener { onDelete(entry) }
    }
}
