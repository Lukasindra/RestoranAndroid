package id.ac.restoran

import android.text.InputType

/** Layar Riwayat: daftar per halaman (cursor), plus pencarian detail lewat ID. */
fun Ui.historyScreen() {
    val pencarian = card()
    field(pencarian, "ID pesanan", vm.lookup, InputType.TYPE_CLASS_NUMBER) { vm.lookup = it }
    button(pencarian, "Buka berdasarkan ID", true) { vm.openDetail(vm.lookup) }

    button(content, "Muat ulang riwayat", true) { vm.loadHistory() }

    if (vm.error != null && vm.historyLoaded) {
        text(content, "Menampilkan riwayat terakhir yang berhasil dimuat.", 13f, false, muted)
    }
    if (vm.history.isEmpty()) {
        val pesan = if (vm.historyLoaded) "Tidak ada pesanan." else "Riwayat belum dimuat."
        text(content, pesan, 15f, false, muted)
    }

    vm.history.forEach { item ->
        val c = card()
        text(c, "#${item.id} • Meja ${item.nomor_meja}", 18f, true)
        statusChip(c, item.status)
        text(c, time(item.dibuat_pada), 13f, false, muted)
        text(c, "Ketuk untuk melihat detail", 12f, false, muted)
        tapCard(c) { vm.openDetail(item.id) }
    }

    if (vm.cursor != null) {
        button(content, "Muat halaman berikutnya") { vm.loadHistory(true) }
    } else if (vm.historyLoaded && vm.history.isNotEmpty()) {
        text(content, "Semua halaman telah dimuat.", 13f, false, muted)
    }
}
