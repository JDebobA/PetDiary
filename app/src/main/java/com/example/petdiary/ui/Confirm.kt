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

/** Свайп влево по элементу списка запрашивает удаление; карточка возвращается на место. */
fun <T> androidx.recyclerview.widget.RecyclerView.onSwipeDelete(
    adapter: androidx.recyclerview.widget.ListAdapter<T, *>, onSwiped: (T) -> Unit
) {
    androidx.recyclerview.widget.ItemTouchHelper(object :
        androidx.recyclerview.widget.ItemTouchHelper.SimpleCallback(0, androidx.recyclerview.widget.ItemTouchHelper.LEFT) {
        override fun onMove(r: androidx.recyclerview.widget.RecyclerView, v: androidx.recyclerview.widget.RecyclerView.ViewHolder,
                            t: androidx.recyclerview.widget.RecyclerView.ViewHolder) = false

        override fun onSwiped(v: androidx.recyclerview.widget.RecyclerView.ViewHolder, direction: Int) {
            val pos = v.bindingAdapterPosition
            if (pos == androidx.recyclerview.widget.RecyclerView.NO_POSITION) return
            val item = adapter.currentList[pos]
            adapter.notifyItemChanged(pos)
            onSwiped(item)
        }
    }).attachToRecyclerView(this)
}
