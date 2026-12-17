package id.ac.restoran

import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.util.TypedValue
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Perkakas untuk membangun tampilan: teks, kartu, tombol, kolom isian, dan pemformat.
 * Setiap layar (MenuScreen.kt, OrderScreen.kt, dst.) memakai kelas ini.
 */
class Ui(val activity: Activity, val vm: RestoranViewModel, val content: LinearLayout, val footer: LinearLayout) {

    // Warna tema.
    val green = Color.parseColor("#176B57")
    val ink = Color.parseColor("#19362E")
    val muted = Color.parseColor("#52675D")
    val red = Color.parseColor("#A53131")

    private val locale = Locale("id", "ID")
    private val zonaWib = ZoneId.of("Asia/Jakarta")

    fun dp(n: Int): Int = (n * activity.resources.displayMetrics.density).toInt()

    // ---------- Pembangun komponen ----------
    fun latar(color: Int, radius: Int = 16): GradientDrawable {
        val bentuk = GradientDrawable()
        bentuk.setColor(color)
        bentuk.cornerRadius = dp(radius).toFloat()
        return bentuk
    }

    fun add(parent: LinearLayout, view: View, bottom: Int = 8) {
        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        )
        params.bottomMargin = dp(bottom)
        parent.addView(view, params)
    }

    fun text(
        parent: LinearLayout,
        value: String,
        size: Float = 15f,
        bold: Boolean = false,
        color: Int = ink,
    ): TextView {
        val view = TextView(activity)
        view.text = value
        view.textSize = size
        view.setTextColor(color)
        if (bold) view.setTypeface(view.typeface, Typeface.BOLD)
        add(parent, view, 6)
        return view
    }

    fun card(parent: LinearLayout = content): LinearLayout {
        val kotak = LinearLayout(activity)
        kotak.orientation = LinearLayout.VERTICAL
        kotak.setPadding(dp(15), dp(15), dp(15), dp(10))
        kotak.background = latar(Color.WHITE)
        add(parent, kotak, 12)
        return kotak
    }

    /** Kartu yang seluruh areanya bisa diketuk (dengan efek sentuh); nonaktif saat request berjalan. */
    fun tapCard(card: LinearLayout, action: () -> Unit) {
        val nilai = TypedValue()
        activity.theme.resolveAttribute(android.R.attr.selectableItemBackground, nilai, true)
        card.foreground = activity.getDrawable(nilai.resourceId)
        card.isEnabled = !vm.busy
        card.setOnClickListener {
            hideKeyboard()
            action()
        }
    }

    /** Warna teks dan latar lencana untuk tiap status pesanan. */
    fun warnaStatus(s: String): Pair<Int, Int> = when (s) {
        "baru" -> Color.parseColor("#1F5FA8") to Color.parseColor("#E3EEFA")
        "diproses" -> Color.parseColor("#8A5A00") to Color.parseColor("#FFF1D6")
        "selesai" -> green to Color.parseColor("#DDF1E8")
        else -> red to Color.parseColor("#FBE3E3") // dibatalkan
    }

    /** Lencana berwarna untuk status: biru = baru, kuning = diproses, hijau = selesai, merah = dibatalkan. */
    fun statusChip(parent: LinearLayout, s: String): TextView {
        val (warnaTeks, warnaLatar) = warnaStatus(s)
        val view = TextView(activity)
        view.text = status(s)
        view.textSize = 13f
        view.setTypeface(view.typeface, Typeface.BOLD)
        view.setTextColor(warnaTeks)
        view.setPadding(dp(12), dp(4), dp(12), dp(4))
        view.background = latar(warnaLatar, 50)
        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        )
        params.bottomMargin = dp(6)
        parent.addView(view, params)
        return view
    }

    /** Tombol dinonaktifkan selama ada request berjalan (mencegah klik ganda). */
    fun button(
        parent: LinearLayout,
        label: String,
        secondary: Boolean = false,
        action: () -> Unit,
    ): Button {
        val view = Button(activity)
        view.text = label
        view.isAllCaps = false
        view.textSize = 15f
        view.isEnabled = !vm.busy
        view.setTextColor(if (secondary) green else Color.WHITE)
        val bg = if (secondary) Color.parseColor("#E5F1E9") else green
        view.background = android.graphics.drawable.RippleDrawable(
            ColorStateList.valueOf(Color.parseColor("#22000000")), latar(bg, 12), null)
        view.minimumHeight = dp(48)
        view.minHeight = dp(48)
        view.alpha = if (vm.busy) 0.5f else 1f
        view.setOnClickListener {
            hideKeyboard()
            action()
        }
        add(parent, view, 5)
        return view
    }

    fun field(
        parent: LinearLayout,
        label: String,
        value: String = "",
        type: Int = InputType.TYPE_CLASS_TEXT,
        change: (String) -> Unit = {},
    ): EditText {
        text(parent, label, 13f, true, muted)
        val input = EditText(activity)
        input.inputType = type
        input.setSingleLine(true)
        input.setText(value)
        input.isSaveEnabled = false
        input.isEnabled = !vm.busy
        input.textSize = 16f
        input.setPadding(dp(12), dp(10), dp(12), dp(10))
        input.minHeight = dp(52)
        input.setTextColor(ink)
        input.setHintTextColor(muted)
        input.background = latar(Color.parseColor("#F1F5F2"), 12).apply { setStroke(dp(1), Color.parseColor("#CEDBD2")) }
        input.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                change(s.toString())
            }
            override fun afterTextChanged(s: Editable?) = Unit
        })
        add(parent, input, 12)
        return input
    }

    fun row(parent: LinearLayout): LinearLayout = LinearLayout(activity).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = android.view.Gravity.CENTER_VERTICAL
        add(parent, this, 8)
    }

    fun divider(parent: LinearLayout) {
        val line = View(activity).apply { setBackgroundColor(Color.parseColor("#E1E8E3")) }
        parent.addView(line, LinearLayout.LayoutParams(-1, dp(1)).apply { bottomMargin = dp(10) })
    }

    fun hideKeyboard() {
        val fokus = activity.currentFocus ?: return
        val imm = activity.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(fokus.windowToken, 0)
        fokus.clearFocus()
    }

    // ---------- Pemformat tampilan ----------
    fun money(n: Long): String = "Rp " + NumberFormat.getIntegerInstance(locale).format(n)

    /** Waktu dari server (UTC, akhiran Z) ditampilkan dalam WIB. */
    fun time(s: String): String = runCatching {
        Instant.parse(s)
            .atZone(zonaWib)
            .format(DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm 'WIB'", locale))
    }.getOrDefault(s)

    fun status(s: String): String = s.replaceFirstChar { it.uppercase() }

    fun tanggal(d: LocalDate): String = d.format(DateTimeFormatter.ofPattern("dd MMMM yyyy", locale))
}