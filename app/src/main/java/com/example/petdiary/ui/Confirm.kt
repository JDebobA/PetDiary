package com.example.petdiary.ui

import android.content.Context
import androidx.appcompat.app.AlertDialog

fun Context.confirmDelete(what: String, onYes: () -> Unit) {
    AlertDialog.Builder(this)
        .setTitle("Удалить $what?")
        .setMessage("Это действие нельзя отменить.")
        .setPositiveButton("Удалить") { _, _ -> onYes() }
        .setNegativeButton("Отмена", null)
        .show()
}
