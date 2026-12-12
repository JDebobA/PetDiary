package com.example.petdiary.ui

import android.app.DatePickerDialog
import android.os.Bundle
import androidx.core.content.ContextCompat
import com.example.petdiary.data.PetLogic
import java.util.Calendar
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import com.example.petdiary.data.AppDatabase
import com.example.petdiary.data.DiaryEntry
import com.example.petdiary.databinding.ActivityAddEditDiaryBinding
import com.example.petdiary.repository.PetRepository
import com.example.petdiary.viewmodel.PetViewModel
import com.example.petdiary.viewmodel.PetViewModelFactory
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.example.petdiary.data.EventType

class AddEditDiaryActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAddEditDiaryBinding
    private lateinit var viewModel: PetViewModel
    private var petId: Long = -1L
    private var entryId: Long = -1L
    private var existingEntry: DiaryEntry? = null

    private var selectedType: EventType = EventType.OTHER

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAddEditDiaryBinding.inflate(layoutInflater)
        setContentView(binding.root)         // 1. setContentView

        setSupportActionBar(binding.toolbar) // 2. setSupportActionBar
        binding.toolbar.title = "Новая запись" // или "Редактировать запись"
        binding.toolbar.setNavigationOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }

        val database = AppDatabase.getDatabase(this)
        val repository = PetRepository(database.petDao(), database.diaryEntryDao())
        viewModel = ViewModelProvider(this, PetViewModelFactory(repository))[PetViewModel::class.java]

        petId = intent.getLongExtra("petId", -1L)
        entryId = intent.getLongExtra("entryId", -1L)

        val today = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(Date())
        binding.editDate.setText(today)

        binding.editDate.isFocusable = false
        binding.editDate.setOnClickListener {
            val c = Calendar.getInstance()
            PetLogic.parseDate(binding.editDate.text.toString())?.let { d -> c.time = d }
            DatePickerDialog(this, { _, y, m, d ->
                binding.editDate.setText(String.format(Locale.US, "%02d.%02d.%04d", d, m + 1, y))
            }, c[Calendar.YEAR], c[Calendar.MONTH], c[Calendar.DAY_OF_MONTH]).show()
        }

        if (entryId != -1L) {
            binding.toolbar.title = "Редактировать запись"
            viewModel.getEntriesForPet(petId).observe(this) { entries ->
                if (existingEntry == null) {
                    val entry = entries.find { it.id == entryId }
                    if (entry != null) {
                        existingEntry = entry
                        binding.editDate.setText(entry.date)
                        binding.editTitle.setText(entry.title)
                        binding.editDescription.setText(entry.description)
                        entry.weight?.let { binding.editWeight.setText(it.toString()) }

                        // Восстанавливаем выбранный тип
                        val type = runCatching { EventType.valueOf(entry.eventType) }
                            .getOrNull() ?: EventType.OTHER
                        selectType(type)
                    }
                }
            }
        } else {
            binding.toolbar.title = "Новая запись"
        }

        binding.buttonSave.setOnClickListener { saveEntry() }
        binding.layoutFeeding.setOnClickListener { selectType(EventType.FEEDING) }
        binding.layoutWalk.setOnClickListener { selectType(EventType.WALK) }
        binding.layoutMedicine.setOnClickListener { selectType(EventType.MEDICINE) }
        binding.layoutCheckup.setOnClickListener { selectType(EventType.CHECKUP) }

    }

    private fun saveEntry() {
        val date = binding.editDate.text.toString().trim()
        val entryTitle = binding.editTitle.text.toString().trim()
        val description = binding.editDescription.text.toString().trim()
        val weightText = binding.editWeight.text.toString().trim()
        val weight = PetLogic.parseWeight(weightText)
        if (weightText.isNotEmpty() && weight == null) {
            binding.editWeight.error = "Введите вес числом, например 4,5"
            return
        }

        if (entryTitle.isEmpty()) {
            binding.editTitle.error = "Введите заголовок записи"
            return
        }

        if (entryId != -1L && existingEntry != null) {
            // Редактирование существующей записи
            viewModel.updateEntry(
                existingEntry!!.copy(
                    date = date,
                    title = entryTitle,
                    description = description,
                    weight = weight,
                    eventType = selectedType.name
                )
            )
        } else {
            // Новая запись
            viewModel.insertEntry(
                DiaryEntry(
                    petId = petId,
                    date = date,
                    title = entryTitle,
                    description = description,
                    weight = weight,
                    eventType = selectedType.name
                )
            )
        }
        finish()
    }

    private fun selectType(type: EventType) {
    selectedType = type
    
    val selectedColor = ContextCompat.getColor(this, com.example.petdiary.R.color.accent_warm)
    val defaultColor = ContextCompat.getColor(this, com.example.petdiary.R.color.card_subtle)

    binding.layoutFeeding.backgroundTintList = android.content.res.ColorStateList.valueOf(
        if (type == EventType.FEEDING) selectedColor else defaultColor
    )
    binding.layoutWalk.backgroundTintList = android.content.res.ColorStateList.valueOf(
        if (type == EventType.WALK) selectedColor else defaultColor
    )
    binding.layoutMedicine.backgroundTintList = android.content.res.ColorStateList.valueOf(
        if (type == EventType.MEDICINE) selectedColor else defaultColor
    )
    binding.layoutCheckup.backgroundTintList = android.content.res.ColorStateList.valueOf(
        if (type == EventType.CHECKUP) selectedColor else defaultColor
    )
}


}
