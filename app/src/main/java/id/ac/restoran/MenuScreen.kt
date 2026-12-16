package id.ac.restoran

import id.ac.restoran.RestoranViewModel.Screen

/** Layar Menu: daftar makanan aktif dari GET menu.php. */
fun Ui.menuScreen() {
    button(content, "Muat ulang menu", true) { vm.loadMenu() }

    if (vm.menu.isEmpty()) {
        val pesan = when {
            vm.busy -> "Memuat menu…"
            vm.error != null -> "Menu belum tersedia."
            else -> "Belum ada makanan aktif."
        }
        text(content, pesan, 15f, false, muted)
    } else {
        text(content, "${vm.menu.size} makanan tersedia", 14f, true, muted)
        vm.menu.forEach { item ->
            val c = card()
            text(c, item.kode_makanan, 12f, true, muted)
            text(c, item.nama_makanan, 19f, true)
            text(c, money(item.harga_rupiah), 17f, true, green)
        }
    }

    if (vm.error != null && vm.menu.isNotEmpty()) {
        text(content, "Menampilkan menu terakhir yang berhasil dimuat.", 13f, false, muted)
    }
    button(content, "Buat pesanan") { vm.go(Screen.ORDER) }
}
