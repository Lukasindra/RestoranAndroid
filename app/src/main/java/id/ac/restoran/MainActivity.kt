package id.ac.restoran

import android.app.AlertDialog
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.viewModels
import id.ac.restoran.RestoranViewModel.Screen

/**
 * Satu-satunya Activity. Tugasnya hanya menggambar ulang layar setiap kali state ViewModel berubah.
 * Isi tiap layar ada di MenuScreen.kt, OrderScreen.kt, HistoryScreen.kt, DetailScreen.kt, StatsScreen.kt.
 */
class MainActivity : ComponentActivity() {
    private val vm: RestoranViewModel by viewModels()
    private lateinit var ui: Ui
    private lateinit var content: LinearLayout
    private lateinit var nav: LinearLayout
    private lateinit var title: TextView
    private lateinit var subtitle: TextView
    private lateinit var progress: ProgressBar
    private lateinit var scroll: ScrollView
    private var previousScreen: Screen? = null
    private var dialogLogin: AlertDialog? = null

    /** Tombol Back: dari Detail ke Riwayat, dari layar lain ke Menu; di Menu keluar aplikasi seperti biasa. */
    private val backCallback = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            if (vm.busy) return
            val tujuan = if (vm.screen == Screen.DETAIL) Screen.HISTORY else Screen.MENU
            vm.go(tujuan)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        content = findViewById(R.id.content)
        nav = findViewById(R.id.nav)
        title = findViewById(R.id.pageTitle)
        subtitle = findViewById(R.id.pageSubtitle)
        progress = findViewById(R.id.progress)
        scroll = findViewById(R.id.scroll)

        ui = Ui(this, vm, content)
        onBackPressedDispatcher.addCallback(this, backCallback)
        vm.changed.observe(this) { render() }
    }

    /** Menggambar ulang seluruh layar dari state ViewModel. */
    private fun render() {
        // Pertahankan posisi gulir bila tetap di layar yang sama.
        val posisi = if (previousScreen == vm.screen) scroll.scrollY else 0
        previousScreen = vm.screen

        content.removeAllViews()
        nav.removeAllViews()
        progress.visibility = if (vm.busy) View.VISIBLE else View.GONE
        backCallback.isEnabled = vm.screen != Screen.MENU

        renderJudul()
        renderNavigasi()
        renderPesan()

        when (vm.screen) {
            Screen.MENU -> ui.menuScreen()
            Screen.ORDER -> ui.orderScreen()
            Screen.HISTORY -> ui.historyScreen()
            Screen.DETAIL -> ui.detailScreen()
            Screen.STATS -> ui.statsScreen()
        }

        scroll.post { scroll.scrollTo(0, posisi) }
        if (!vm.sudahLogin) tampilkanLogin()
    }

    private fun tampilkanLogin() {
        if (dialogLogin?.isShowing == true) return
        val nama = EditText(this).apply { hint = "Username"; setSingleLine() }
        val sandi = EditText(this).apply {
            hint = "Kata sandi"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val isi = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(ui.dp(20), ui.dp(8), ui.dp(20), 0)
            addView(nama)
            addView(sandi)
        }
        dialogLogin = AlertDialog.Builder(this)
            .setTitle("Masuk")
            .setMessage(vm.error ?: "Masukkan akun uji dari dosen.")
            .setView(isi)
            .setCancelable(false)
            .setPositiveButton("Masuk") { _, _ ->
                dialogLogin = null
                vm.login(nama.text.toString().trim(), sandi.text.toString())
            }
            .show()
    }

    override fun onDestroy() {
        dialogLogin?.dismiss()
        super.onDestroy()
    }

    private fun renderJudul() {
        val (judul, subjudul) = when (vm.screen) {
            Screen.MENU -> "Menu makanan" to "Daftar makanan aktif dari server"
            Screen.ORDER -> "Pesanan baru" to "Pilih menu dan tentukan jumlah porsi"
            Screen.HISTORY -> "Riwayat pesanan" to "Telusuri pesanan berdasarkan ID"
            Screen.DETAIL -> "Detail pesanan" to "Periksa item, total, dan status"
            Screen.STATS -> "Statistik harian" to "Rekap pesanan berdasarkan tanggal WIB"
        }
        title.text = judul
        subtitle.text = subjudul
    }

    private fun renderNavigasi() {
        nav.visibility = View.VISIBLE
        val tab = listOf(
            Screen.MENU to "Menu",
            Screen.ORDER to "Pesan",
            Screen.HISTORY to "Riwayat",
            Screen.STATS to "Statistik",
        )
        for ((layar, label) in tab) {
            // Saat di Detail, tab Riwayat tetap ditandai aktif.
            val aktif = vm.screen == layar || (vm.screen == Screen.DETAIL && layar == Screen.HISTORY)
            val tombol = Button(this)
            tombol.text = label
            tombol.textSize = 12f
            tombol.isAllCaps = false
            tombol.minimumWidth = 0
            tombol.minWidth = 0
            tombol.setPadding(0, 0, 0, 0)
            tombol.isEnabled = !vm.busy
            tombol.setTextColor(if (aktif) Color.WHITE else ui.ink)
            tombol.backgroundTintList = ColorStateList.valueOf(if (aktif) ui.green else Color.parseColor("#EDF3EE"))
            tombol.setOnClickListener {
                ui.hideKeyboard()
                vm.go(layar)
            }
            val params = LinearLayout.LayoutParams(0, ui.dp(48), 1f)
            params.marginEnd = ui.dp(2)
            nav.addView(tombol, params)
        }
    }

    /** Pesan error (dengan tombol coba kembali), pesan sukses, dan indikator "menghubungi server". */
    private fun renderPesan() {
        vm.error?.let { pesan ->
            val kartu = ui.card()
            ui.text(kartu, pesan, 14f, true, ui.red)
            vm.retry?.let { ulangi -> ui.button(kartu, "Coba kembali", true, ulangi) }
        }
        vm.info?.let { ui.text(content, it, 14f, true, ui.green) }
        if (vm.busy) ui.text(content, "Menghubungi server…", 13f, false, ui.muted)
    }
}