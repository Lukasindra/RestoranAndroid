package id.ac.restoran

import android.app.AlertDialog
import id.ac.restoran.RestoranViewModel.Screen

/** Layar Detail: rincian pesanan + tombol ubah status sesuai alur (lihat tujuanStatus di Models.kt). */
fun Ui.detailScreen() {
    val d = vm.detail ?: return

    val judul = card()
    text(judul, "Pesanan #${d.id}", 22f, true)
    text(judul, "Meja ${d.nomor_meja}", 17f, true, green)
    statusChip(judul, d.status)
    text(judul, time(d.dibuat_pada), 13f, false, muted)

    val c = card()
    text(c, "Rincian makanan", 18f, true)
    d.items.forEach { item ->
        text(c, item.nama_makanan, 18f, true)
        text(c, "${item.kode_makanan} • ${item.jumlah_porsi} × ${money(item.harga_satuan_rupiah)}")
        text(c, money(item.subtotal_rupiah), 16f, true, green)
        divider(c)
    }

    val total = card()
    text(total, "Total pesanan", 14f, true, muted)
    text(total, money(d.total_rupiah), 28f, true, green)

    // Hanya tombol untuk transisi yang diizinkan; status akhir tidak punya tombol.
    tujuanStatus(d.status).forEach { tujuan ->
        val label = when (tujuan) { "dibatalkan" -> "Batalkan pesanan"; "diproses" -> "Mulai proses pesanan"; else -> "Tandai selesai" }
        button(content, label, tujuan == "dibatalkan") { konfirmasiStatus(d, tujuan) }.apply { if (tujuan == "dibatalkan") setTextColor(red) }
    }

    button(content, "Muat ulang detail", true) { vm.openDetail(d.id) }
    button(content, "Kembali ke riwayat", true) { vm.go(Screen.HISTORY) }
}

private fun Ui.konfirmasiStatus(d: Detail, tujuan: String) {
    AlertDialog.Builder(activity)
        .setTitle("Konfirmasi status")
        .setMessage("Ubah pesanan #${d.id} menjadi $tujuan?")
        .setNegativeButton("Kembali", null)
        .setPositiveButton("Ya") { _, _ -> vm.patch(tujuan) }
        .show()
}