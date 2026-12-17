package id.ac.restoran

import android.app.AlertDialog
import android.text.InputType
import android.widget.LinearLayout
import java.time.LocalDate
import java.time.ZoneId

fun Ui.historyScreen() {
    val filters = card()
    val search = field(filters, "Cari ID atau nomor meja", vm.historySearch) { vm.historySearch = it }
    search.hint = "Contoh: 12"
    button(filters, "Status: ${status(vm.historyStatus)}  ▾", true) {
        val states = listOf("semua", "baru", "diproses", "selesai", "dibatalkan")
        AlertDialog.Builder(activity).setTitle("Filter status")
            .setSingleChoiceItems(states.map { status(it) }.toTypedArray(), states.indexOf(vm.historyStatus)) { dialog, i ->
                dialog.dismiss(); vm.historyStatus = states[i]; vm.refreshUi()
            }.setNegativeButton("Batal", null).show()
    }
    val range = vm.historyRange
    button(filters, if (range == null) "Semua tanggal  ▾" else "${tanggal(range.start)} – ${tanggal(range.end)}", true) {
        val now = LocalDate.now(ZoneId.of("Asia/Jakarta"))
        AlertDialog.Builder(activity).setTitle("Filter tanggal").setItems(arrayOf("Semua tanggal", "Pilih rentang")) { _, i ->
            if (i == 0) vm.selectHistoryRange(null) else pickRange(range ?: DateRange(now, now)) { vm.selectHistoryRange(it) }
        }.show()
    }
    button(filters, "Muat ulang riwayat", true) { vm.loadHistory() }
    val direct = card()
    field(direct, "Buka pesanan berdasarkan ID (seluruh riwayat)", vm.lookup, InputType.TYPE_CLASS_NUMBER) { vm.lookup = it }
    button(direct, "Buka detail", true) { vm.openDetail(vm.lookup) }
    val label = text(content, "", 13f, false, muted)
    val list = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
    add(content, list)
    fun renderList() {
        list.removeAllViews()
        val q = vm.historySearch.trim()
        val filtered = vm.history.filter { (vm.historyStatus == "semua" || it.status == vm.historyStatus) && (q.isEmpty() || it.id.contains(q) || it.nomor_meja.toString().contains(q)) }
        label.text = "${filtered.size} dari ${vm.history.size} pesanan yang sudah dimuat"
        if (filtered.isEmpty()) text(list, if (vm.busy) "Memuat riwayat…" else "Tidak ada pesanan yang cocok pada halaman yang dimuat.", 14f, false, muted)
        for (item in filtered) {
            val c = card(list)
            text(c, "Meja ${item.nomor_meja}", 20f, true)
            text(c, "Pesanan #${item.id} • ${time(item.dibuat_pada)}", 14f, false, muted)
            statusChip(c, item.status)
            text(c, "Lihat detail  ›", 13f, true, green)
            tapCard(c) { vm.openDetail(item.id) }
        }
    }
    search.addTextChangedListener(object : android.text.TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { renderList() }
        override fun afterTextChanged(s: android.text.Editable?) = Unit
    })
    renderList()
    if (vm.cursor != null) button(content, "Muat halaman berikutnya") { vm.loadHistory(true) }
    else if (vm.historyLoaded) text(content, "Semua halaman telah dimuat.", 13f, false, muted)
    if (vm.error != null && vm.historyLoaded) text(content, "Menampilkan data terakhir yang berhasil dimuat.", 13f, false, red)
}