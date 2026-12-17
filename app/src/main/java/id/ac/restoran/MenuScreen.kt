package id.ac.restoran

import android.graphics.Color
import id.ac.restoran.RestoranViewModel.Screen

/** Beranda operasional; tidak menampilkan statistik yang belum dimuat. */
fun Ui.menuScreen() {
    val hero = card()
    hero.background = latar(green)
    text(hero, "Halo, Pelayan!", 25f, true, Color.WHITE)
    text(hero, "Siap melayani pelanggan?", 15f, false, Color.WHITE)
    text(hero, "${vm.menu.size} menu tersedia", 18f, true, Color.WHITE)
    val actions = card()
    text(actions, "Akses cepat", 18f, true)
    if (vm.pending != null) {
        text(actions, "Ada transaksi yang belum dikonfirmasi.", 14f, true, red)
        button(actions, "Periksa transaksi tertunda") { vm.go(Screen.ORDER) }
    } else button(actions, "+ Buat pesanan baru") { vm.go(Screen.ORDER) }
    button(actions, "Lihat riwayat", true) { vm.go(Screen.HISTORY) }
    button(actions, "Lihat statistik", true) { vm.go(Screen.STATS) }
    val menu = card()
    text(menu, "Katalog menu", 19f, true)
    if (vm.menu.isEmpty()) text(menu, if (vm.busy) "Memuat menu…" else "Belum ada menu aktif.", 14f, false, muted)
    vm.menu.take(5).forEach { item ->
        text(menu, item.nama_makanan, 16f, true)
        text(menu, "${item.kode_makanan} • ${money(item.harga_rupiah)}", 14f, false, muted)
        divider(menu)
    }
    if (vm.menu.size > 5) button(menu, "Lihat semua ${vm.menu.size} menu", true) { vm.go(Screen.ORDER) }
    button(menu, "Muat ulang menu", true) { vm.loadMenu() }
}