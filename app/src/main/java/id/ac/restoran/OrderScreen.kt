package id.ac.restoran

import android.app.AlertDialog
import android.graphics.Typeface
import android.text.InputType
import android.widget.TextView

/**
 * Layar Pesanan baru. Jika ada transaksi tertunda (hasil POST belum pasti),
 * yang ditampilkan adalah kartu "Kirim ulang" dan bukan formulir baru.
 */
fun Ui.orderScreen() {
    val tertunda = vm.pending
    if (tertunda != null) {
        kartuTransaksiTertunda(tertunda)
        return
    }

    val formMeja = card()
    field(formMeja, "Nomor meja (1–999)", vm.table, InputType.TYPE_CLASS_NUMBER) { vm.table = it }

    if (vm.menu.isEmpty()) {
        text(content, "Menu belum tersedia.")
        button(content, "Muat menu", true) { vm.loadMenu() }
        return
    }

    text(content, "Isi porsi untuk makanan yang dipilih. Kosong atau 0 berarti tidak dipesan.", 14f, false, muted)

    // Estimasi hanya bantuan tampilan; total resmi selalu dari respons server.
    val estimasi = TextView(activity)
    estimasi.textSize = 20f
    estimasi.setTypeface(estimasi.typeface, Typeface.BOLD)
    estimasi.setTextColor(green)

    fun perbaruiEstimasi() {
        val total = vm.menu.sumOf { m ->
            val porsi = vm.portions[m.kode_makanan]?.trim()?.toLongOrNull()?.takeIf { n -> n in 1..999 } ?: 0L
            m.harga_rupiah * porsi
        }
        estimasi.text = "Estimasi: ${money(total)}"
    }

    vm.menu.forEach { m ->
        val item = card()
        text(item, m.nama_makanan, 18f, true)
        text(item, "${m.kode_makanan} • ${money(m.harga_rupiah)}", 14f, false, muted)
        field(item, "Jumlah porsi", vm.portions[m.kode_makanan].orEmpty(), InputType.TYPE_CLASS_NUMBER) {
            vm.portions[m.kode_makanan] = it
            perbaruiEstimasi()
        }
    }

    perbaruiEstimasi()
    add(content, estimasi)
    text(content, "Total akhir mengikuti respons server.", 13f, false, muted)
    button(content, "Kirim pesanan") { vm.sendOrder() }
}

private fun Ui.kartuTransaksiTertunda(p: Pending) {
    val c = card()
    text(c, "Transaksi belum dikonfirmasi", 19f, true, red)
    text(c, "Meja ${p.body.nomor_meja} • ${p.body.items.size} jenis makanan")
    p.body.items.forEach { text(c, "${it.kode_makanan} × ${it.jumlah_porsi}") }
    text(c, "Kirim ulang dengan kunci dan isi yang sama agar tidak tercatat dua kali.", 14f, false, muted)
    button(c, "Kirim ulang transaksi") { vm.sendOrder() }
    button(c, "Lepas transaksi lokal", true) {
        AlertDialog.Builder(activity)
            .setTitle("Periksa riwayat dahulu")
            .setMessage(
                "Pesanan mungkin sudah tercatat di server. Melepas kunci lokal tidak membatalkan " +
                    "pesanan server. Lanjutkan hanya setelah memeriksa riwayat.",
            )
            .setNegativeButton("Kembali", null)
            .setPositiveButton("Lepas") { _, _ -> vm.abandon() }
            .show()
    }
}
