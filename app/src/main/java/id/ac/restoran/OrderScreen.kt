package id.ac.restoran

import android.app.AlertDialog
import android.graphics.Color
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** Katalog dan pemesanan berada dalam satu layar; perubahan porsi tidak merender ulang layar. */
fun Ui.orderScreen() {
    vm.pending?.let { kartuTransaksiTertunda(it); return }
    val form = card()
    val tableInput = field(form, "Nomor meja (1–999)", vm.table, InputType.TYPE_CLASS_NUMBER) { vm.table = it }
    tableInput.hint = "Contoh: 4"
    if (vm.menu.isEmpty()) {
        text(content, if (vm.busy) "Memuat menu…" else "Menu belum tersedia.", 14f, false, muted)
        button(content, "Muat menu", true) { vm.loadMenu() }
        return
    }
    val searchCard = card()
    val search = field(searchCard, "Cari menu", vm.menuSearch) { vm.menuSearch = it }
    search.hint = "Nama atau kode makanan"
    val results = text(content, "", 14f, true, muted)
    val list = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
    add(content, list)
    footer.visibility = View.VISIBLE
    val summary = text(footer, "", 13f, false, muted)
    val totalView = text(footer, "", 24f, true, green)
    val review = button(footer, "Review pesanan") { reviewOrder() }
    fun refreshCart() {
        val selected = vm.menu.filter { (vm.portions[it.kode_makanan]?.toIntOrNull() ?: 0) > 0 }
        val count = selected.sumOf { vm.portions[it.kode_makanan]?.toIntOrNull() ?: 0 }
        val total = selected.sumOf { it.harga_rupiah * (vm.portions[it.kode_makanan]?.toLongOrNull() ?: 0L) }
        summary.text = "$count porsi • ${selected.size} jenis makanan"
        totalView.text = "Estimasi ${money(total)}"
        val tableValid = vm.table.trim().toIntOrNull()?.let { it in 1..999 } == true
        val valid = tableValid && selected.size in 1..50
        review.isEnabled = valid && !vm.busy
        review.alpha = if (review.isEnabled) 1f else 0.5f
        tableInput.error = if (vm.table.isNotBlank() && !tableValid) "Nomor meja harus 1–999" else null
    }
    fun renderItems() {
        list.removeAllViews()
        val filtered = vm.menu.filter { it.nama_makanan.contains(vm.menuSearch.trim(), true) || it.kode_makanan.contains(vm.menuSearch.trim(), true) }
        results.text = "${filtered.size} menu tersedia"
        if (filtered.isEmpty()) text(list, "Tidak ada menu yang cocok.", 14f, false, muted)
        for (m in filtered) {
            val item = card(list)
            text(item, m.nama_makanan, 18f, true)
            text(item, "${m.kode_makanan} • ${money(m.harga_rupiah)}", 15f, true, green)
            val controls = row(item)
            val label = TextView(activity).apply { text = "Jumlah porsi"; textSize = 14f; setTextColor(muted) }
            controls.addView(label, LinearLayout.LayoutParams(0, -2, 1f))
            val minus = Button(activity).apply { text = "−"; contentDescription = "Kurangi ${m.nama_makanan}" }
            val number = Button(activity).apply { contentDescription = "Ubah jumlah ${m.nama_makanan}"; isAllCaps = false }
            val plus = Button(activity).apply { text = "+"; contentDescription = "Tambah ${m.nama_makanan}" }
            fun current() = vm.portions[m.kode_makanan]?.toIntOrNull() ?: 0
            fun update() {
                number.text = current().toString()
                minus.isEnabled = current() > 0 && !vm.busy
                plus.isEnabled = current() < 999 && !vm.busy
                number.isEnabled = !vm.busy
            }
            fun set(n: Int) {
                if (n > 0 && current() == 0 && vm.portions.count { (it.value.toIntOrNull() ?: 0) > 0 } >= 50) {
                    android.widget.Toast.makeText(activity, "Maksimal 50 jenis makanan", android.widget.Toast.LENGTH_SHORT).show()
                    return
                }
                if (n == 0) vm.portions.remove(m.kode_makanan) else vm.portions[m.kode_makanan] = n.toString()
                update()
                refreshCart()
            }
            for (b in listOf(minus, number, plus)) {
                b.minWidth = 0; b.minimumWidth = 0; b.setPadding(0, 0, 0, 0)
                b.setTextColor(green); b.background = latar(Color.parseColor("#E5F1E9"), 12)
                controls.addView(b, LinearLayout.LayoutParams(dp(if (b == number) 64 else 48), dp(48)).apply { marginStart = dp(4) })
            }
            minus.setOnClickListener { set((current() - 1).coerceAtLeast(0)) }
            plus.setOnClickListener { set((current() + 1).coerceAtMost(999)) }
            number.setOnClickListener {
                val input = android.widget.EditText(activity).apply { inputType = InputType.TYPE_CLASS_NUMBER; setText(current().toString()); selectAll() }
                val dialog = AlertDialog.Builder(activity).setTitle("Porsi ${m.nama_makanan}").setView(input)
                    .setNegativeButton("Batal", null).setPositiveButton("Simpan", null).create()
                dialog.setOnShowListener {
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                        val n = input.text.toString().toIntOrNull()
                        if (n == null || n !in 0..999) input.error = "Masukkan 0–999" else { set(n); dialog.dismiss() }
                    }
                }; dialog.show()
            }
            update()
        }
    }
    tableInput.addTextChangedListener(watcher { refreshCart() })
    search.addTextChangedListener(watcher { renderItems() })
    renderItems()
    refreshCart()
}

private fun watcher(action: () -> Unit) = object : android.text.TextWatcher {
    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = action()
    override fun afterTextChanged(s: android.text.Editable?) = Unit
}

private fun Ui.reviewOrder() {
    val request = runCatching { validasiPesanan(vm.table, vm.portions) }.getOrElse {
        AlertDialog.Builder(activity).setMessage(it.message).setPositiveButton("OK", null).show(); return
    }
    val body = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(12), dp(20), dp(12)) }
    text(body, "Meja ${request.nomor_meja}", 20f, true)
    var total = 0L
    for (item in request.items) {
        val food = vm.menu.firstOrNull { it.kode_makanan == item.kode_makanan } ?: return
        val subtotal = food.harga_rupiah * item.jumlah_porsi
        total += subtotal
        text(body, "${food.nama_makanan} × ${item.jumlah_porsi}\n${money(subtotal)}", 15f)
        divider(body)
    }
    text(body, "Estimasi total: ${money(total)}", 22f, true, green)
    text(body, "Total resmi mengikuti respons server.", 13f, false, muted)
    val scroll = ScrollView(activity).apply { addView(body) }
    AlertDialog.Builder(activity).setTitle("Review pesanan").setView(scroll)
        .setNegativeButton("Edit", null).setPositiveButton("Kirim pesanan") { _, _ -> vm.sendOrder() }.show()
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