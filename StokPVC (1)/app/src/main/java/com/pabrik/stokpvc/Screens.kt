package com.pabrik.stokpvc

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

private val page = Modifier.fillMaxSize().padding(horizontal = 16.dp)
private val gap = Arrangement.spacedBy(10.dp)

private fun spec(t: Int, color: String) = "$t mm • $color"

@Composable
fun StockScreen(vm: MainViewModel) {
    val stocks by vm.stocks.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var thick by rememberSaveable { mutableStateOf(0) }
    var color by rememberSaveable { mutableStateOf("") }
    var adding by rememberSaveable { mutableStateOf(false) }
    if (adding) {
        BackHandler { adding = false }
        Column(Modifier.fillMaxSize()) {
            TextButton(onClick = { adding = false }) { Text("← Kembali ke Stok Gudang") }
            InScreen(vm, manual = true)
        }
        return
    }
    val colors = stocks.map { it.color }.distinctBy { colorKey(it) }
    val words = cleanText(query).lowercase().split(" ")
    val shown = stocks.filter { s ->
        val text = "${s.thickness}mm ${s.colorKey} ${s.size}"
        (thick == 0 || s.thickness == thick) && (color.isEmpty() || s.colorKey == colorKey(color)) &&
            words.all { it in text }
    }

    LazyColumn(page, verticalArrangement = gap, contentPadding = PaddingValues(vertical = 12.dp)) {
        item {
            Card(
                Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Column(Modifier.padding(20.dp)) {
                    Text("Total stok gudang")
                    Text("${stocks.sumOf { it.qty.toLong() }} lembar", style = MaterialTheme.typography.headlineLarge)
                }
            }
        }
        item {
            Button(onClick = { adding = true }, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                Text("+ Tambah Stok Manual")
            }
        }
        item { Field(query, { query = it }, "Cari (mis. 12mm putih)") }
        item {
            Row(horizontalArrangement = gap) {
                Dropdown("Tebal", if (thick == 0) "Semua" else "$thick mm",
                    listOf("Semua" to { thick = 0 }) + THICKNESSES.map { t -> "$t mm" to { thick = t } },
                    Modifier.weight(1f))
                Dropdown("Warna", color.ifEmpty { "Semua" },
                    listOf("Semua" to { color = "" }) + colors.map { c -> c to { color = c } },
                    Modifier.weight(1f))
            }
        }
        if (shown.isEmpty()) item { Text("Tidak ada data stok.") }
        items(shown, key = { it.id }) { s ->
            InfoCard(spec(s.thickness, s.color), "${s.size} cm" + if (s.qty == 0) " • HABIS" else "", "${s.qty} lbr")
        }
    }
}

@Composable
fun InScreen(vm: MainViewModel, manual: Boolean = false) {
    var note by rememberSaveable { mutableStateOf("") }
    var head by rememberSaveable { mutableStateOf("") }
    var time by rememberSaveable { mutableStateOf(System.currentTimeMillis()) }
    var thick by rememberSaveable { mutableStateOf(0) }
    var colorChoice by rememberSaveable { mutableStateOf("Putih") }
    var custom by rememberSaveable { mutableStateOf("") }
    var size by rememberSaveable { mutableStateOf("122x244") }
    var qty by rememberSaveable { mutableStateOf("") }
    var tried by rememberSaveable { mutableStateOf(false) }

    val color = if (colorChoice == "Custom") custom else colorChoice
    val validSize = normalizeSize(size)
    val amount = qty.toIntOrNull() ?: 0

    Column(page.verticalScroll(rememberScrollState()).padding(vertical = 12.dp), verticalArrangement = gap) {
        Text(if (manual) "Tambah Stok Manual" else "Stok Masuk dari Produksi", style = MaterialTheme.typography.titleLarge)
        if (!manual) Field(head, { head = it }, "Nama Kepala Shift",
            error = if (tried && head.isBlank()) "Wajib diisi" else null)
        DateTimeField(if (manual) "Dicatat" else "Masuk", time, vm.dark) { time = it }
        Dropdown("Ketebalan", if (thick == 0) "Pilih" else "$thick mm",
            THICKNESSES.map { t -> "$t mm" to { thick = t } })
        if (tried && thick == 0) Text("Pilih ketebalan", color = MaterialTheme.colorScheme.error)
        Dropdown("Warna", colorChoice, listOf("Putih", "Abu", "Custom").map { c -> c to { colorChoice = c } })
        if (colorChoice == "Custom") Field(custom, { custom = it }, "Nama warna pesanan",
            error = if (tried && custom.isBlank()) "Wajib diisi" else null)
        Field(size, { size = it }, "Ukuran P x L (cm)",
            error = if (validSize == null) "Contoh format: 122x244" else null)
        Field(qty, { qty = it }, if (manual) "Jumlah yang ditambahkan (lembar)" else "Jumlah masuk (lembar)", number = true,
            error = if (tried && amount <= 0) "Harus lebih dari 0" else null)
        if (manual) Field(note, { note = it }, "Keterangan (opsional)")
        SaveButton(vm.saving) {
            tried = true
            if ((manual || head.isNotBlank()) && thick != 0 && color.isNotBlank() && validSize != null && amount > 0) {
                val reset = {
                    qty = ""
                    note = ""
                    tried = false
                    time = System.currentTimeMillis()
                }
                if (manual) vm.addManual(thick, color, validSize, amount, time, note, reset)
                else vm.stockIn(thick, color, validSize, amount, time, head, reset)
            }
        }
    }
}

@Composable
fun OutScreen(vm: MainViewModel) {
    var tab by rememberSaveable { mutableStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tab) {
            listOf("Penjualan Customer", "Barang Reject").forEachIndexed { i, title ->
                Tab(selected = tab == i, onClick = { tab = i }, text = { Text(title) })
            }
        }
        key(tab) { OutForm(vm, reject = tab == 1) }
    }
}

@Composable
private fun OutForm(vm: MainViewModel, reject: Boolean) {
    val stocks by vm.stocks.collectAsStateWithLifecycle()
    var deliveryNo by rememberSaveable { mutableStateOf("") }
    var time by rememberSaveable { mutableStateOf(System.currentTimeMillis()) }
    var stockId by rememberSaveable { mutableStateOf(0L) }
    var qty by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var tried by rememberSaveable { mutableStateOf(false) }

    val item = stocks.find { it.id == stockId }
    val amount = qty.toIntOrNull() ?: 0
    fun label(s: Stock) = "${spec(s.thickness, s.color)} • ${s.size} (sisa ${s.qty})"
    val qtyError = when {
        item != null && amount > item.qty -> "Stok tidak cukup! Sisa ${item.qty} lembar"
        tried && amount <= 0 -> "Harus lebih dari 0"
        else -> null
    }

    Column(page.verticalScroll(rememberScrollState()).padding(vertical = 12.dp), verticalArrangement = gap) {
        if (!reject) Field(deliveryNo, { deliveryNo = it }, "Nomor Surat Jalan",
            error = if (tried && deliveryNo.isBlank()) "Wajib diisi" else null)
        DateTimeField("Keluar", time, vm.dark) { time = it }
        Dropdown("Item", item?.let { label(it) } ?: "Pilih dari gudang",
            stocks.filter { it.qty > 0 }.map { s -> label(s) to { stockId = s.id } })
        if (tried && item == null) Text("Pilih item", color = MaterialTheme.colorScheme.error)
        Field(qty, { qty = it }, if (reject) "Jumlah reject (lembar)" else "Jumlah keluar (lembar)",
            number = true, error = qtyError)
        if (reject) Field(note, { note = it }, "Alasan reject (opsional)")
        SaveButton(vm.saving) {
            tried = true
            if ((reject || deliveryNo.isNotBlank()) && item != null && amount in 1..item.qty) {
                vm.stockOut(item.id, amount, if (reject) TxType.REJECT else TxType.SALE, time,
                    if (reject) "" else deliveryNo, note) {
                    deliveryNo = ""
                    stockId = 0L
                    qty = ""
                    note = ""
                    tried = false
                    time = System.currentTimeMillis()
                }
            }
        }
    }
}

@Composable
fun HistoryScreen(vm: MainViewModel) {
    val history by vm.history.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf("") }
    val filters = listOf("" to "Semua", TxType.IN to "Masuk", TxType.INITIAL to "Manual", TxType.SALE to "Customer", TxType.REJECT to "Reject")
    val shown = history.filter { filter.isEmpty() || it.type == filter }

    Column(page) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            filters.forEach { (type, name) ->
                FilterChip(selected = filter == type, onClick = { filter = type }, label = { Text(name) })
            }
        }
        LazyColumn(verticalArrangement = gap, contentPadding = PaddingValues(vertical = 8.dp)) {
            if (shown.isEmpty()) item { Text("Belum ada transaksi.") }
            items(shown, key = { it.id }) { t ->
                val info = when (t.type) {
                    TxType.IN -> "STOK MASUK • Shift: ${t.shiftHead}"
                    TxType.INITIAL -> "STOK MANUAL" + if (t.note.isNotEmpty()) " • ${t.note}" else ""
                    TxType.SALE -> "CUSTOMER • SJ: ${t.deliveryNo}"
                    else -> "REJECT" + if (t.note.isNotEmpty()) " • ${t.note}" else ""
                }
                InfoCard(
                    "${spec(t.thickness, t.color)} • ${t.size}",
                    "$info\n${formatTime(t.time)}",
                    (if (t.type == TxType.IN || t.type == TxType.INITIAL) "+" else "−") + t.qty
                )
            }
        }
    }
}
