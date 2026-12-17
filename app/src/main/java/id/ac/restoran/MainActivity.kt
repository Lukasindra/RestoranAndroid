package id.ac.restoran

import android.graphics.Color
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.viewModels
import id.ac.restoran.RestoranViewModel.Screen

class MainActivity : ComponentActivity() {
    private val vm: RestoranViewModel by viewModels()
    private lateinit var ui: Ui
    private lateinit var content: LinearLayout
    private lateinit var nav: LinearLayout
    private lateinit var footer: LinearLayout
    private lateinit var title: TextView
    private lateinit var subtitle: TextView
    private lateinit var progress: ProgressBar
    private lateinit var scroll: ScrollView
    private var previousScreen: Screen? = null
    private var username = ""
    private var password = ""
    private var showPassword = false
    private val backCallback = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            if (!vm.busy) vm.go(if (vm.screen == Screen.DETAIL) Screen.HISTORY else Screen.MENU)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        content = findViewById(R.id.content)
        nav = findViewById(R.id.nav)
        footer = findViewById(R.id.footer)
        title = findViewById(R.id.pageTitle)
        subtitle = findViewById(R.id.pageSubtitle)
        progress = findViewById(R.id.progress)
        scroll = findViewById(R.id.scroll)
        ui = Ui(this, vm, content, footer)
        onBackPressedDispatcher.addCallback(this, backCallback)
        vm.changed.observe(this) { render() }
        vm.statsProgress.observe(this) { value ->
            content.findViewWithTag<TextView>("statsProgress")?.text = value
        }
    }

    private fun render() {
        val posisi = if (previousScreen == vm.screen && vm.sudahLogin) scroll.scrollY else 0
        previousScreen = if (vm.sudahLogin) vm.screen else null
        content.removeAllViews()
        nav.removeAllViews()
        footer.removeAllViews()
        footer.visibility = View.GONE
        progress.visibility = if (vm.busy) View.VISIBLE else View.GONE
        backCallback.isEnabled = vm.sudahLogin && vm.screen != Screen.MENU
        if (!vm.sudahLogin) {
            nav.visibility = View.GONE
            title.text = "Selamat datang"
            subtitle.text = "Sistem operasional restoran"
            renderLogin()
        } else {
            password = ""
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
        }
        scroll.post { scroll.scrollTo(0, posisi) }
    }

    private fun renderLogin() {
        val c = ui.card()
        ui.text(c, "Meja Resto", 30f, true, ui.green)
        ui.text(c, "Masuk untuk mulai mengelola pesanan pelanggan.", 15f, false, ui.muted)
        vm.error?.let { ui.text(c, it, 14f, true, ui.red) }
        val name = ui.field(c, "Username", username) { username = it }
        val pass = ui.field(c, "Kata sandi", password,
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD) { password = it }
        val toggle = CheckBox(this).apply {
            text = "Tampilkan kata sandi"
            isChecked = showPassword
            isEnabled = !vm.busy
            setOnCheckedChangeListener { _, checked ->
                showPassword = checked
                pass.transformationMethod = if (checked) null else android.text.method.PasswordTransformationMethod.getInstance()
                pass.setSelection(pass.length())
            }
        }
        pass.transformationMethod = if (showPassword) null else android.text.method.PasswordTransformationMethod.getInstance()
        ui.add(c, toggle)
        ui.button(c, if (vm.busy) "Memeriksa akun…" else "Masuk") {
            if (username.trim().isEmpty()) name.error = "Username wajib diisi"
            if (password.isEmpty()) pass.error = "Kata sandi wajib diisi"
            if (username.trim().isNotEmpty() && password.isNotEmpty()) vm.login(username.trim(), password)
        }
        ui.text(content, "MEJA RESTO • PELAYAN", 12f, true, ui.muted).gravity = Gravity.CENTER
    }

    private fun renderJudul() {
        val (judul, subjudul) = when (vm.screen) {
            Screen.MENU -> "Beranda" to "Kelola pesanan pelanggan"
            Screen.ORDER -> "Pesanan baru" to "Pilih menu dan jumlah porsi"
            Screen.HISTORY -> "Riwayat pesanan" to "Cari dan kelola status pesanan"
            Screen.DETAIL -> "Detail pesanan" to "Rincian dan status transaksi"
            Screen.STATS -> "Statistik" to "Rekap berdasarkan periode WIB"
        }
        title.text = judul
        subtitle.text = subjudul
    }

    private fun renderNavigasi() {
        nav.visibility = View.VISIBLE
        val tabs = listOf(Triple(Screen.MENU, "Beranda", R.drawable.ic_home),
            Triple(Screen.ORDER, "Pesan", R.drawable.ic_order),
            Triple(Screen.HISTORY, "Riwayat", R.drawable.ic_history),
            Triple(Screen.STATS, "Statistik", R.drawable.ic_stats))
        for ((screen, label, icon) in tabs) {
            val active = vm.screen == screen || (vm.screen == Screen.DETAIL && screen == Screen.HISTORY)
            val color = if (active) ui.green else ui.muted
            val tab = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(0, ui.dp(5), 0, ui.dp(5))
                background = android.graphics.drawable.RippleDrawable(
                    android.content.res.ColorStateList.valueOf(Color.parseColor("#22000000")),
                    ui.latar(if (active) Color.parseColor("#DCEFE6") else Color.WHITE, 14), null)
                contentDescription = label + if (active) ", dipilih" else ""
                isSelected = active
                isEnabled = !vm.busy
                isFocusable = true
                setOnClickListener { ui.hideKeyboard(); vm.go(screen) }
            }
            tab.addView(ImageView(this).apply { setImageResource(icon); setColorFilter(color); importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO }, LinearLayout.LayoutParams(ui.dp(24), ui.dp(24)))
            tab.addView(TextView(this).apply { text = label; textSize = 12f; setTextColor(color); gravity = Gravity.CENTER; importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO })
            nav.addView(tab, LinearLayout.LayoutParams(0, ui.dp(60), 1f).apply { marginEnd = ui.dp(2) })
        }
    }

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