package com.pabrik.stokpvc

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = Repository(AppDb.get(app))
    private val prefs = app.getSharedPreferences("settings", Context.MODE_PRIVATE)

    val stocks = repo.stocks.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val history = repo.history.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    var dark by mutableStateOf(prefs.getBoolean("dark", false))
        private set
    var message by mutableStateOf<String?>(null)
    var saving by mutableStateOf(false)
        private set

    fun toggleTheme() {
        dark = !dark
        prefs.edit().putBoolean("dark", dark).apply()
    }

    fun stockIn(t: Int, color: String, size: String, qty: Int, time: Long, head: String, done: () -> Unit) =
        save(done) {
            repo.stockIn(t, color, size, qty, time, cleanText(head))
            null
        }

    fun addManual(t: Int, color: String, size: String, qty: Int, time: Long, note: String, done: () -> Unit) =
        save(done) {
            repo.stockIn(t, color, size, qty, time, "", TxType.INITIAL, cleanText(note))
            null
        }

    fun stockOut(id: Long, qty: Int, type: String, time: Long, deliveryNo: String, note: String, done: () -> Unit) =
        save(done) {
            if (repo.stockOut(id, qty, type, time, cleanText(deliveryNo), cleanText(note))) null
            else "Stok tidak cukup"
        }

    // Satu penyimpanan dalam satu waktu: mencegah tombol ditekan ganda
    private fun save(done: () -> Unit, block: suspend () -> String?) {
        if (saving) return
        saving = true
        viewModelScope.launch {
            try {
                val error = block()
                message = error ?: "Data berhasil disimpan"
                if (error == null) done()
            } catch (e: Exception) {
                message = "Gagal menyimpan: ${e.message}"
            } finally {
                saving = false
            }
        }
    }
}
