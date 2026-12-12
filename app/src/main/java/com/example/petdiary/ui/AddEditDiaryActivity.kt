package com.example.petdiary.ui

import android.app.DatePickerDialog
import android.os.Bundle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
    private var selectedMood = 0
    private var selectedPhoto: String? = null
    private var selectedDate = ""
    private var saved = false

    private fun setDate(iso: String) {
        selectedDate = iso
        binding.editDate.setText(PetLogic.display(iso))
    }

    /** Фото, которое выбрали, но не сохранили, удаляется, чтобы не копить мусор. */
    private fun dropUnsavedPhoto() {
        val p = selectedPhoto ?: return
        if (p != existingEntry?.photoPath) Photos.delete(p)
    }

    override fun onDestroy() {
        if (!saved) dropUnsavedPhoto()
        super.onDestroy()
    }

    private val pickPhoto = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            dropUnsavedPhoto()
            selectedPhoto = null
            showPhoto()
            // Декодирование большого снимка — в фоне, иначе слабый телефон зависает
            lifecycleScope.launch {
                selectedPhoto = withContext(Dispatchers.IO) { Photos.import(this@AddEditDiaryActivity, uri) }
                showPhoto()
            }
        }
    }

    private fun showPhoto() {
        binding.imagePreview.visibility = if (selectedPhoto == null) android.view.View.GONE else android.view.View.VISIBLE
        Photos.show(binding.imagePreview, selectedPhoto, 800)
    }

    private fun selectMood(m: Int) {
        selectedMood = if (selectedMood == m) 0 else m
        listOf(binding.moodGood, binding.moodOk, binding.moodBad).forEachIndexed { i, v ->
            v.alpha = if (selectedMood == 0 || selectedMood == i + 1) 1f else 0.35f
        }
    }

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

        setDate(PetLogic.toIso(Date()))

        binding.editDate.isFocusable = false
        binding.editDate.setOnClickListener {
            val c = Calendar.getInstance()
            PetLogic.parseDate(selectedDate)?.let { d -> c.time = d }
            DatePickerDialog(this, { _, y, m, d ->
                setDate(PetLogic.toIso(y, m, d))
            }, c[Calendar.YEAR], c[Calendar.MONTH], c[Calendar.DAY_OF_MONTH]).show()
        }

        if (entryId != -1L) {
            binding.toolbar.title = "Редактировать запись"
            viewModel.getEntriesForPet(petId).observe(this) { entries ->
                if (existingEntry == null) {
                    val entry = entries.find { it.id == entryId }
                    if (entry != null) {
                        existingEntry = entry
                        setDate(entry.date)
                        binding.editTitle.setText(entry.title)
                        binding.editDescription.setText(entry.description)
                        entry.weight?.let { binding.editWeight.setText(it.toString()) }

                        // Восстанавливаем выбранный тип
                        val type = runCatching { EventType.valueOf(entry.eventType) }
                            .getOrNull() ?: EventType.OTHER
                        selectType(type)
                        selectedPhoto = entry.photoPath
                        showPhoto()
                        selectedMood = 0
                        selectMood(entry.mood)
                    }
                }
            }
        } else {
            binding.toolbar.title = "Новая запись"
        }

        binding.imagePreview.setOnLongClickListener {
            dropUnsavedPhoto(); selectedPhoto = null; showPhoto(); true
        }
        binding.buttonPhoto.setOnClickListener { pickPhoto.launch("image/*") }
        binding.buttonTemplate.setOnClickListener {
            val t = PetLogic.templates
            androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Шаблон записи")
                .setItems(t.map { "${it.type.emoji}  ${it.title}" }.toTypedArray()) { _, i ->
                    selectType(t[i].type)
                    binding.editTitle.setText(t[i].title)
                    binding.editDescription.setText(t[i].description)
                }.show()
        }
        binding.moodGood.setOnClickListener { selectMood(1) }
        binding.moodOk.setOnClickListener { selectMood(2) }
        binding.moodBad.setOnClickListener { selectMood(3) }
        binding.buttonMoreTypes.setOnClickListener {
            val all = EventType.values()
            androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Тип события")
                .setItems(all.map { "${it.emoji}  ${it.title}" }.toTypedArray()) { _, i -> selectType(all[i]) }
                .show()
        }
        binding.buttonSave.setOnClickListener { saveEntry() }
        binding.layoutFeeding.setOnClickListener { selectType(EventType.FEEDING) }
        binding.layoutWalk.setOnClickListener { selectType(EventType.WALK) }
        binding.layoutMedicine.setOnClickListener { selectType(EventType.MEDICINE) }
        binding.layoutCheckup.setOnClickListener { selectType(EventType.CHECKUP) }

    }

    private fun saveEntry() {
        val date = selectedDate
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
                    eventType = selectedType.name,
                    mood = selectedMood,
                    photoPath = selectedPhoto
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
                    eventType = selectedType.name,
                    mood = selectedMood,
                    photoPath = selectedPhoto
                )
            )
        }
        existingEntry?.photoPath?.takeIf { it != selectedPhoto }?.let { Photos.delete(it) }
        saved = true
        finish()
    }

    private fun selectType(type: EventType) {
    selectedType = type
    binding.buttonMoreTypes.text = if (type in listOf(EventType.FEEDING, EventType.WALK, EventType.MEDICINE, EventType.CHECKUP)) "Другие типы событий…" else "${type.emoji} ${type.title} (изменить)"
    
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
