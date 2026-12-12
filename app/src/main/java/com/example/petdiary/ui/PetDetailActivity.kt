package com.example.petdiary.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.petdiary.data.AppDatabase
import com.example.petdiary.data.EventType
import com.example.petdiary.data.PetLogic
import com.example.petdiary.databinding.ActivityPetDetailBinding
import com.example.petdiary.repository.PetRepository
import com.example.petdiary.repository.TrackingRepository
import com.example.petdiary.viewmodel.PetViewModel
import com.example.petdiary.viewmodel.PetViewModelFactory
import kotlinx.coroutines.launch

class PetDetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPetDetailBinding
    private lateinit var viewModel: PetViewModel
    private lateinit var adapter: DiaryAdapter
    private var petId: Long = -1L

    private lateinit var trackingRepository: TrackingRepository
    private lateinit var repository: PetRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPetDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbar)
        binding.toolbar.setNavigationOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }

        petId = intent.getLongExtra("petId", -1L)
        binding.toolbar.title = intent.getStringExtra("petName") ?: "Питомец"

        val database = AppDatabase.getDatabase(this)
        repository = PetRepository(database.petDao(), database.diaryEntryDao())
        viewModel = ViewModelProvider(this, PetViewModelFactory(repository))[PetViewModel::class.java]
        trackingRepository = TrackingRepository(database.diaryEntryDao())

        adapter = DiaryAdapter(
            onEditClick = { entry ->
                val intent = Intent(this, AddEditDiaryActivity::class.java)
                intent.putExtra("petId", petId)
                intent.putExtra("entryId", entry.id)
                startActivity(intent)
            },
            onDeleteClick = { entry -> confirmDelete("запись") { viewModel.deleteEntry(entry) } }
        )

        binding.recyclerViewEntries.layoutManager = LinearLayoutManager(this)
        binding.recyclerViewEntries.adapter = adapter

        viewModel.getEntriesForPet(petId).observe(this) { entries ->
            val sorted = PetLogic.newestFirst(entries)
            allSorted = sorted
            applyFilter()
            streak = PetLogic.streak(sorted)
            binding.calendar.setEntries(sorted)
            val weights = sorted.filter { it.weight != null }.reversed()
            binding.weightChart.setData(weights.map { it.weight!! }, weights.firstOrNull()?.date?.let { PetLogic.display(it) } ?: "", weights.lastOrNull()?.date?.let { PetLogic.display(it) } ?: "",
                com.example.petdiary.data.Insights.forecast(sorted)?.takeIf { it.r2 >= 0.5 }?.kg)
            binding.textInsights.text = "🤖 Анализ дневника\n" + com.example.petdiary.data.Insights.report(sorted).joinToString("\n")
            binding.textBadges.text = PetLogic.badges(sorted).joinToString("   ")
            lastWeight = sorted.firstOrNull { it.weight != null }?.weight
            showHeader()
            loadWeeklyStats()
            binding.textEmptyEntries.visibility = if (entries.isEmpty()) View.VISIBLE else View.GONE
        }

        binding.editSearch.addTextChangedListener(object : android.text.TextWatcher {
            override fun afterTextChanged(s: android.text.Editable?) { shown = 30; applyFilter() }
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
        })
        binding.recyclerViewEntries.onSwipeDelete(adapter) { e -> confirmDelete("запись") { viewModel.deleteEntry(e) } }
        binding.buttonMore.setOnClickListener { shown += 30; applyFilter() }
        binding.calendar.onDay = { day -> binding.editSearch.setText(day) }
        for ((btn, type) in listOf(binding.quickFeeding to EventType.FEEDING, binding.quickWalk to EventType.WALK, binding.quickMedicine to EventType.MEDICINE)) {
            btn.setOnClickListener {
                val today = PetLogic.toIso(java.util.Date())
                viewModel.insertEntry(com.example.petdiary.data.DiaryEntry(petId = petId, date = today, title = type.title, description = "", eventType = type.name))
                android.widget.Toast.makeText(this, "${type.emoji} ${type.title}: записано", android.widget.Toast.LENGTH_SHORT).show()
            }
        }
        binding.buttonShareCard.setOnClickListener {
            lifecycleScope.launch {
                val pet = repository.getPetById(petId) ?: return@launch
                val sub = listOfNotNull(
                    pet.breed.ifBlank { pet.species }.ifBlank { null }, PetLogic.ageText(pet.birthDate),
                    if (streak > 1) "🔥 $streak дн. подряд" else null
                ).joinToString(" · ")
                val badges = PetLogic.badges(allSorted).reversed()
                val uri = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    ShareCard.create(this@PetDetailActivity, PetLogic.avatar(pet.species), pet.name, sub, badges)
                }
                startActivity(Intent.createChooser(
                    Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Поделиться карточкой"))
            }
        }
        binding.buttonReport.setOnClickListener {
            lifecycleScope.launch {
                val pet = repository.getPetById(petId) ?: return@launch
                val report = PetLogic.vetReport(pet, allSorted)
                val uri = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    PdfExport.create(this@PetDetailActivity, "report_${pet.name}".replace(" ", "_"), report)
                }
                val send = Intent(Intent.ACTION_SEND).setType("application/pdf")
                    .putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    .putExtra(Intent.EXTRA_SUBJECT, "Дневник: ${pet.name}")
                startActivity(Intent.createChooser(send, "Отправить отчёт"))
            }
        }

        // Карточка питомца открывает редактирование
        (binding.textPetName.parent as View).setOnClickListener {
            startActivity(Intent(this, AddEditPetActivity::class.java).putExtra("petId", petId))
        }

        binding.fabAddEntry.setOnClickListener {
            val intent = Intent(this, AddEditDiaryActivity::class.java)
            intent.putExtra("petId", petId)
            startActivity(intent)
        }

        binding.iconDeletePet.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("Удалить питомца?")
                .setMessage("Все записи этого питомца тоже будут удалены.")
                .setPositiveButton("Удалить") { _, _ ->
                    lifecycleScope.launch {
                        val pet = repository.getPetById(petId)
                        if (pet != null) repository.deletePet(pet)
                        finish()
                    }
                }
                .setNegativeButton("Отмена", null)
                .show()
        }
    }

    private var lastWeight: Double? = null
    private var streak = 0
    private var allSorted: List<com.example.petdiary.data.DiaryEntry> = emptyList()

    private var shown = 30

    /** Показываем по 30 записей: список лежит внутри ScrollView и создаёт все элементы сразу. */
    private fun applyFilter() {
        val found = PetLogic.search(allSorted, binding.editSearch.text.toString())
        adapter.submitList(found.take(shown))
        binding.buttonMore.visibility = if (found.size > shown) View.VISIBLE else View.GONE
        binding.buttonMore.text = "Показать ещё (${found.size - shown})"
    }

    override fun onResume() {
        super.onResume()
        showHeader()
    }

    private fun showHeader() {
        lifecycleScope.launch {
            val pet = repository.getPetById(petId) ?: return@launch
            binding.toolbar.title = pet.name
            binding.textPetName.text = pet.name
            binding.imagePetAvatar.text = PetLogic.avatar(pet.species)
            binding.textPetBreed.text = listOfNotNull(
                pet.breed.ifBlank { pet.species }.ifBlank { null },
                PetLogic.ageText(pet.birthDate),
                lastWeight?.let { "$it кг" },
                if (streak > 1) "🔥 $streak дн. подряд" else null,
                PetLogic.daysToBirthday(pet.birthDate)?.let { d ->
                    when { d == 0 -> "🎂 Сегодня день рождения!"; d <= 14 -> "🎂 день рождения через $d дн."; else -> null }
                }
            ).joinToString(", ") + "\nНажмите, чтобы изменить"
        }
    }

    private fun loadWeeklyStats() {
        lifecycleScope.launch {
            val stats = trackingRepository.getWeeklyStats(petId)
            binding.textFeedingCount.text = (stats[EventType.FEEDING] ?: 0).toString()
            binding.textWalkCount.text = (stats[EventType.WALK] ?: 0).toString()
            binding.textMedicineCount.text = (stats[EventType.MEDICINE] ?: 0).toString()
        }
    }
}