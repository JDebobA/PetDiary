package com.example.petdiary.ui

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.View
import androidx.core.content.ContextCompat
import com.example.petdiary.R
import com.example.petdiary.data.PetLogic
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.petdiary.data.DiaryEntry
import com.example.petdiary.databinding.ItemDiaryEntryBinding
import com.example.petdiary.data.EventType

class DiaryAdapter(
    private val onEditClick: (DiaryEntry) -> Unit,
    private val onDeleteClick: (DiaryEntry) -> Unit
) : ListAdapter<DiaryEntry, DiaryAdapter.EntryViewHolder>(DiaryDiffCallback()) {

    inner class EntryViewHolder(val binding: ItemDiaryEntryBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): EntryViewHolder {
        val binding = ItemDiaryEntryBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return EntryViewHolder(binding)
    }

    override fun onBindViewHolder(holder: EntryViewHolder, position: Int) {
        val entry = getItem(position)
        holder.binding.textDate.text = PetLogic.display(entry.date)
        holder.binding.textTitle.text = entry.title
        holder.binding.textDescription.text = entry.description
        holder.binding.textWeight.text = entry.weight?.let { "Вес: $it кг" } ?: ""
        holder.binding.buttonEdit.setOnClickListener { onEditClick(entry) }
        holder.binding.buttonDelete.setOnClickListener { onDeleteClick(entry) }
        val type = runCatching { EventType.valueOf(entry.eventType) }.getOrNull() ?: EventType.OTHER
        holder.binding.textEventType.text = type.displayName() + when (entry.mood) { 1 -> " 😊"; 2 -> " 😐"; 3 -> " 😿"; else -> "" }

        holder.binding.buttonEdit.setOnClickListener { onEditClick(entry) }
        holder.binding.buttonDelete.setOnClickListener { onDeleteClick(entry) }

        val icon = type.emoji
        holder.binding.textEventTypeIcon.text = icon
        val color = when (type) {
            EventType.FEEDING -> R.color.type_feeding
            EventType.WALK, EventType.TRAINING -> R.color.type_walk
            EventType.MEDICINE, EventType.VACCINATION, EventType.PARASITES, EventType.ILLNESS -> R.color.type_medicine
            EventType.CHECKUP, EventType.GROOMING, EventType.BATH -> R.color.type_checkup
            EventType.OTHER -> R.color.type_other
        }
        holder.binding.textEventTypeIcon.backgroundTintList =
            ColorStateList.valueOf(ContextCompat.getColor(holder.itemView.context, color))
        holder.binding.textWeight.visibility = if (entry.weight == null) View.GONE else View.VISIBLE
        val photo = entry.photoPath?.takeIf { java.io.File(it).exists() }
        holder.binding.imagePhoto.visibility = if (photo == null) View.GONE else View.VISIBLE
        Photos.show(holder.binding.imagePhoto, photo, 480)
        holder.binding.imagePhoto.setOnClickListener {
            val ctx = holder.itemView.context
            val uri = androidx.core.content.FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", java.io.File(photo ?: return@setOnClickListener))
            ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW).setDataAndType(uri, "image/jpeg")
                .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION))
        }
        holder.binding.textDescription.visibility = if (entry.description.isBlank()) View.GONE else View.VISIBLE
    }

    class DiaryDiffCallback : DiffUtil.ItemCallback<DiaryEntry>() {
        override fun areItemsTheSame(oldItem: DiaryEntry, newItem: DiaryEntry) = oldItem.id == newItem.id
        override fun areContentsTheSame(oldItem: DiaryEntry, newItem: DiaryEntry) = oldItem == newItem
    }
}
