package com.example.petdiary.data

/** Тип события в дневнике питомца. В базе хранится имя константы. */
enum class EventType(val title: String, val emoji: String) {
    FEEDING("Кормление", "🍗"),
    WALK("Прогулка", "🦮"),
    MEDICINE("Лекарство", "💉"),
    CHECKUP("Осмотр", "🩺"),
    VACCINATION("Вакцинация", "🛡️"),
    PARASITES("Обработка от паразитов", "🦟"),
    GROOMING("Груминг", "✂️"),
    BATH("Купание", "🛁"),
    TRAINING("Обучение", "🎓"),
    ILLNESS("Плохое самочувствие", "🤒"),
    OTHER("Другое", "📃");

    fun displayName(): String = title
}
