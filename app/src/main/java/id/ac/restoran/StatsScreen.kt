package id.ac.restoran

import android.app.DatePickerDialog
import android.app.AlertDialog
import android.widget.LinearLayout
import android.view.View
import java.time.LocalDate

fun Ui.pickDate(initial: LocalDate, onSelected: (LocalDate) -> Unit) {
    DatePickerDialog(activity, { _, y, m, d -> onSelected(LocalDate.of(y, m + 1, d)) },
        initial.year, initial.monthValue - 1, initial.dayOfMonth).show()
}

/** Rentang bebas disimpan hanya jika kedua tanggal valid dan pengguna menekan Terapkan. */
fun Ui.pickRange(initial: DateRange, onSelected: (DateRange) -> Unit) {
    var start = initial.start
    var end = initial.end
    val body = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(8), dp(20), dp(8)) }
    button(body, "Mulai: ${tanggal(start)}", true) {
        pickDate(start) { start = it; (body.getChildAt(0) as android.widget.Button).text = "Mulai: ${tanggal(start)}" }
    }
    button(body, "Akhir: ${tanggal(end)}", true) {
        pickDate(end) { end = it; (body.getChildAt(1) as android.widget.Button).text = "Akhir: ${tanggal(end)}" }
    }
    val warning = text(body, "", 13f, false, red)
    val dialog = AlertDialog.Builder(activity).setTitle("Pilih rentang tanggal")
        .setView(body).setNegativeButton("Batal", null).setPositiveButton("Terapkan", null).create()
    dialog.setOnShowListener {
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            if (end.isBefore(start)) warning.text = "Tanggal akhir tidak boleh sebelum tanggal awal."
            else { dialog.dismiss(); onSelected(DateRange(start, end)) }
        }
    }
    dialog.show()
}

fun Ui.statsScreen() {
    val pilih = card()
    text(pilih, "Periode laporan", 14f, true, muted)
    val modes = `StatsPeriod.kt`.entries
    button(pilih, vm.statsPeriod.label + "  ▾", true) {
        AlertDialog.Builder(activity).setTitle("Jenis statistik")
            .setSingleChoiceItems(modes.map { it.label }.toTypedArray(), modes.indexOf(vm.statsPeriod)) { dialog, index ->
                dialog.dismiss()
                val period = modes[index]
                if (period == `StatsPeriod.kt`.CUSTOM) pickRange(vm.statsRange) { vm.selectCustomRange(it) }
                else vm.selectPeriod(period)
            }.setNegativeButton("Batal", null).show()
    }
    val r = vm.statsRange
    val rangeLabel = if (r.start == r.end) tanggal(r.start) else "${tanggal(r.start)} – ${tanggal(r.end)}"
    text(pilih, rangeLabel, 17f, true)
    if (vm.statsPeriod == `StatsPeriod.kt`.CUSTOM) {
        button(pilih, "Ubah rentang tanggal", true) { pickRange(r) { vm.selectCustomRange(it) } }
    } else {
        button(pilih, "Pilih tanggal acuan", true) { pickDate(vm.date) { vm.selectDate(it) } }
        val nav = row(pilih)
        fun shift(step: Long) = when (vm.statsPeriod) {
            `StatsPeriod.kt`.DAILY -> vm.date.plusDays(step)
            `StatsPeriod.kt`.WEEKLY -> vm.date.plusWeeks(step)
            `StatsPeriod.kt`.MONTHLY -> vm.date.plusMonths(step)
            `StatsPeriod.kt`.YEARLY -> vm.date.plusYears(step)
            `StatsPeriod.kt`.CUSTOM -> vm.date
        }
        for ((label, step) in listOf("‹ Sebelumnya" to -1L, "Berikutnya ›" to 1L)) {
            val b = android.widget.Button(activity).apply {
                text = label; isAllCaps = false; isEnabled = !vm.busy
                setTextColor(green); minHeight = dp(48)
                setOnClickListener { vm.selectDate(shift(step)) }
            }
            nav.addView(b, LinearLayout.LayoutParams(0, -2, 1f))
        }
    }
    button(pilih, "Tampilkan statistik") { vm.loadStats() }
    if (vm.busy) {
        val progress = text(pilih, vm.statsProgress.value.orEmpty(), 13f, false, muted)
        // MainActivity updates this TextView without rebuilding the screen for every detail request.
        progress.tag = "statsProgress"
        button(pilih, "Batalkan pemuatan", true) { vm.cancelStats() }.apply { isEnabled = true; alpha = 1f }
    }
    val s = vm.stats
    if (s == null) {
        text(content, "Pilih periode lalu tampilkan statistik.", 14f, false, muted)
        return
    }
    val old = s.tanggal != r.start.toString() || s.tanggalAkhir != r.end.toString() || !vm.statsFresh || vm.busy
    val resultRange = "${tanggal(LocalDate.parse(s.tanggal))} – ${tanggal(LocalDate.parse(s.tanggalAkhir))}"
    if (old) text(content, "Data terakhir: $resultRange. Bukan hasil terbaru untuk pilihan ini.", 14f, true, red)
    val nilai = card()
    nilai.background = latar(green)
    val white = android.graphics.Color.WHITE
    text(nilai, "Nilai pesanan selesai", 14f, true, white)
    text(nilai, money(s.pendapatan), 28f, true, white)
    text(nilai, resultRange, 13f, false, white)
    val rekap = card()
    text(rekap, "Total pesanan", 14f, true, muted)
    text(rekap, "${s.total}", 30f, true)
    val percentage = if (s.total == 0) 0.0 else 100.0 * s.selesai / s.total
    text(rekap, "${String.format(java.util.Locale("id", "ID"), "%.1f", percentage)}% pesanan selesai", 15f, true, green)
    val chart = card()
    text(chart, "Distribusi status", 18f, true)
    for ((state, count) in listOf("baru" to s.baru, "diproses" to s.diproses, "selesai" to s.selesai, "dibatalkan" to s.dibatalkan)) {
        text(chart, "${status(state)}  •  $count", 14f, true)
        val (fg, bg) = warnaStatus(state)
        val track = android.widget.FrameLayout(activity).apply { background = latar(bg, 8) }
        val bar = View(activity).apply { background = latar(fg, 8) }
        track.addView(bar, android.widget.FrameLayout.LayoutParams(0, -1))
        chart.addView(track, LinearLayout.LayoutParams(-1, dp(10)).apply { bottomMargin = dp(14) })
        track.post { bar.layoutParams = bar.layoutParams.apply { width = if (s.total == 0) 0 else (track.width * count.toDouble() / s.total).toInt() } }
    }
    text(content, "Berdasarkan tanggal pembuatan pesanan (WIB), bukan tanggal pembayaran. Status mengikuti pembacaan server. Rentang panjang dapat membutuhkan waktu lebih lama.", 13f, false, muted)
}