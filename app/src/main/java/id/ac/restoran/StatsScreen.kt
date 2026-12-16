package id.ac.restoran

import android.app.DatePickerDialog
import java.time.LocalDate

/** Layar Statistik: pilih tanggal, lalu rekap per status dan nilai pesanan selesai. */
fun Ui.statsScreen() {
    val pilih = card()
    text(pilih, "Tanggal laporan", 14f, true, muted)
    button(pilih, tanggal(vm.date), true) { tampilkanPemilihTanggal() }
    button(pilih, "Tampilkan statistik") { vm.loadStats() }

    val s = vm.stats
    if (s == null) {
        text(content, "Pilih tanggal lalu tampilkan statistik.", 14f, false, muted)
        return
    }

    // Tandai bila yang tampil adalah hasil lama (tanggal berbeda, gagal, atau sedang memuat).
    if (s.tanggal != vm.date.toString() || vm.error != null || vm.busy) {
        text(
            content,
            "Data terakhir berhasil dimuat untuk ${s.tanggal}; bukan hasil terbaru untuk permintaan ini.",
            14f, true, red,
        )
    }

    val rekap = card()
    text(rekap, "Rekap ${s.tanggal} (WIB)", 14f, true, muted)
    text(rekap, "${s.total} pesanan", 28f, true)
    text(rekap, "Baru: ${s.baru}\nDiproses: ${s.diproses}\nSelesai: ${s.selesai}\nDibatalkan: ${s.dibatalkan}", 17f)

    val nilai = card()
    text(nilai, "Nilai pesanan selesai", 14f, true, muted)
    text(nilai, money(s.pendapatan), 27f, true, green)

    text(content, "Dihitung berdasarkan tanggal pembuatan pesanan; status sesuai hasil pembacaan server.", 13f, false, muted)
}

private fun Ui.tampilkanPemilihTanggal() {
    val sekarang = vm.date
    DatePickerDialog(
        activity,
        { _, tahun, bulan, hari -> vm.selectDate(LocalDate.of(tahun, bulan + 1, hari)) },
        sekarang.year,
        sekarang.monthValue - 1,
        sekarang.dayOfMonth,
    ).show()
}
