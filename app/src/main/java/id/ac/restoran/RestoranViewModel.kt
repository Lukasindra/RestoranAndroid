package id.ac.restoran

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.google.gson.Gson
import okhttp3.Credentials
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import org.json.JSONObject
import retrofit2.HttpException
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

/**
 * Menyimpan seluruh state aplikasi dan menjalankan semua request.
 * MainActivity hanya menggambar state ini; setiap perubahan diumumkan lewat [changed].
 */
class RestoranViewModel(app: Application) : AndroidViewModel(app) {

    enum class Screen { MENU, ORDER, HISTORY, DETAIL, STATS }

    // ---------- State untuk UI ----------
    val changed = MutableLiveData(Unit)

    var screen = Screen.MENU
        private set
    var busy = false
        private set
    var error: String? = null
        private set
    var retry: (() -> Unit)? = null
        private set
    var info: String? = null
        private set

    var menu = emptyList<Makanan>()
        private set
    var history = emptyList<Ringkasan>()
        private set
    var historyLoaded = false
        private set
    var cursor: String? = null
        private set
    var detail: Detail? = null
        private set
    var pending: Pending? = null
        private set
    var stats: Statistik? = null
        private set
    var date: LocalDate = LocalDate.now(ZoneId.of("Asia/Jakarta"))
        private set

    // Isian formulir yang sedang diketik (diubah langsung oleh UI).
    var statsPeriod = `StatsPeriod.kt`.DAILY
        private set
    var statsRange = periodRange(statsPeriod, date)
        private set
    var statsFresh = false
        private set
    val statsProgress = MutableLiveData("")
    private var requestJob: Job? = null
    var menuSearch = ""
    var historySearch = ""
    var historyStatus = "semua"
    var historyRange: DateRange? = null
        private set
    var table = ""
    val portions = linkedMapOf<String, String>()
    var lookup = ""

    // ---------- Sumber daya internal ----------
    /** Header Basic Auth hanya disimpan di memori, tidak pernah ditulis ke penyimpanan atau log. */
    private var auth: String? = null
    var sudahLogin = false
        private set

    private val api: RestoranApi = buatApi(auth = { auth })
    private val prefs = app.getSharedPreferences("pending_order", 0)
    private val pendingSlot = UUID.nameUUIDFromBytes((BuildConfig.BASE_URL + "|anonymous").toByteArray()).toString()

    init {
        // Pulihkan transaksi POST yang belum terkonfirmasi (misalnya aplikasi ditutup saat koneksi putus).
        pending = prefs.getString(pendingSlot, null)?.let { Gson().fromJson(it, Pending::class.java) }
    }

    fun login(username: String, password: String) {
        runRequest {
            auth = Credentials.basic(username, password, Charsets.UTF_8)
            try {
                menu = api.menu().data
                portions.keys.retainAll(menu.map { it.kode_makanan }.toSet())
                // Jangan menampilkan riwayat, detail, atau rekap dari sesi sebelumnya.
                history = emptyList()
                historyLoaded = false
                cursor = null
                detail = null
                stats = null
                statsFresh = false
                screen = Screen.MENU
                sudahLogin = true
            } finally {
                if (!sudahLogin) auth = null
            }
        }
    }

    fun refreshUi() = notifyUi()

    private fun notifyUi() {
        changed.value = Unit
    }

    private fun clearMessages() {
        error = null
        retry = null
        info = null
    }

    /**
     * Pola tunggal untuk semua request: tolak bila masih sibuk (cegah klik ganda),
     * tampilkan indikator, jalankan, lalu ubah error menjadi pesan yang mudah dipahami.
     */
    private fun runRequest(again: (() -> Unit)? = null, action: suspend () -> Unit) {
        if (busy) return
        busy = true
        clearMessages()
        notifyUi()
        requestJob = viewModelScope.launch {
            try {
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = friendly(e)
                if (e is HttpException && e.code() == 401) { auth = null; sudahLogin = false }
                // Kesalahan isian (validasi) harus dibetulkan pengguna, jadi tidak ada tombol "Coba kembali".
                retry = if (e is IllegalArgumentException) null else again
            } finally {
                busy = false
                notifyUi()
            }
        }
    }

    // ---------- Pesan error ----------
    private fun friendly(e: Exception): String = when (e) {
        is HttpException -> pesanHttp(e)
        is IOException -> "Koneksi gagal atau terputus. Periksa jaringan, lalu coba kembali."
        is IllegalArgumentException -> e.message ?: "Isian tidak valid."
        is IllegalStateException -> e.message ?: "Data belum lengkap."
        else -> "Respons tidak dapat diproses. Periksa koneksi dan konfigurasi API."
    }

    private fun pesanHttp(e: HttpException): String {
        val code = e.code()
        val isiBody = e.response()?.errorBody()?.string().orEmpty()
        val dariServer = runCatching { JSONObject(isiBody).optString("pesan") }.getOrNull().orEmpty()
        val cadangan = when (code) {
            400 -> "Periksa format permintaan atau ID."
            401 -> "Username atau kata sandi salah."
            404 -> "Pesanan atau jalur API tidak ditemukan."
            409 -> "Konflik status atau kunci pesanan."
            415 -> "Format data bukan JSON."
            422 -> "Periksa isian pesanan."
            in 500..599 -> "Gangguan server. Coba kembali."
            else -> "Permintaan gagal."
        }
        val pakaiCadangan = code == 401 || code in 500..599 || dariServer.isBlank()
        return "HTTP $code — ${if (pakaiCadangan) cadangan else dariServer}"
    }

    // ---------- Navigasi ----------
    fun go(to: Screen) {
        if (busy) return
        screen = to
        clearMessages()
        notifyUi()
        when (to) {
            Screen.HISTORY -> loadHistory()
            Screen.MENU, Screen.ORDER -> if (menu.isEmpty()) loadMenu()
            else -> Unit
        }
    }

    // ---------- Menu ----------
    fun loadMenu() {
        runRequest(again = { loadMenu() }) {
            menu = api.menu().data
            // Buang isian porsi untuk makanan yang sudah tidak ada di menu.
            portions.keys.retainAll(menu.map { it.kode_makanan }.toSet())
        }
    }

    // ---------- Riwayat dan detail ----------
    fun loadHistory(more: Boolean = false) {
        if (more && cursor == null) return
        runRequest(again = { loadHistory(more) }) {
            val oldCursor = if (more) cursor else null
            val result = api.daftar(oldCursor, historyRange?.start?.toString(), historyRange?.end?.toString())
            check(result.sebelum_berikutnya == null || result.sebelum_berikutnya != oldCursor) {
                "Cursor halaman tidak maju."
            }
            val lama = if (more) history else emptyList()
            history = (lama + result.data).distinctBy { it.id } // tanpa ID ganda
            cursor = result.sebelum_berikutnya
            historyLoaded = true
        }
    }

    fun selectHistoryRange(range: DateRange?) {
        if (busy) return
        historyRange = range
        history = emptyList()
        historyLoaded = false
        cursor = null
        loadHistory()
    }

    fun openDetail(id: String) {
        val clean = id.trim()
        val bentukValid = clean.matches(Regex("[1-9][0-9]{0,19}"))
        val melebihiBatas = clean.length == 20 && clean > "18446744073709551615"
        if (!bentukValid || melebihiBatas) {
            error = "ID pesanan tidak valid."
            notifyUi()
            return
        }
        runRequest(again = { openDetail(clean) }) {
            detail = api.detail(clean).data
            screen = Screen.DETAIL
        }
    }

    // ---------- Ubah status ----------
    fun patch(status: String) {
        val current = detail ?: return
        if (status !in tujuanStatus(current.status)) return // hanya transisi yang diizinkan alur status
        runRequest(again = { patch(status) }) {
            val baru = api.ubah(current.id, StatusRequest(status)).data
            detail = baru // tampilan mengikuti respons server
            history = history.map { if (it.id == current.id) it.copy(status = baru.status) else it }
            statsFresh = false
            info = "Status berhasil diperbarui."
        }
    }

    // ---------- Pesanan baru (idempotensi) ----------
    private fun savePending(value: Pending?) {
        val editor = prefs.edit()
        if (value == null) editor.remove(pendingSlot) else editor.putString(pendingSlot, Gson().toJson(value))
        check(editor.commit()) {
            "Penyimpanan transaksi lokal gagal. Jangan membuat pesanan baru sebelum memeriksa riwayat."
        }
        pending = value
    }

    /** Kunci dan isi baru disimpan DULU ke penyimpanan lokal, baru dikirim. */
    private fun buatTransaksiBaru(): Pending {
        val transaksi = Pending(UUID.randomUUID().toString(), validasiPesanan(table, portions))
        savePending(transaksi)
        return transaksi
    }

    /**
     * Kirim pesanan. Bila ada transaksi tertunda, yang dikirim ulang adalah kunci dan isi LAMA,
     * sehingga server mengembalikan 200 dengan ID yang sama (tidak tercatat dua kali).
     */
    fun sendOrder() {
        if (busy) return
        runRequest(again = { sendOrder() }) {
            val transaction = pending ?: buatTransaksiBaru()
            val response = api.buat(transaction.key, transaction.body)

            if (!response.isSuccessful) {
                // Penolakan pasti (400/415/422): transaksi tidak tercatat, kunci boleh dibuang.
                // Selain itu (409, 5xx, dll.) hasil belum pasti: simpan untuk dikirim ulang.
                if (response.code() in listOf(400, 415, 422)) savePending(null)
                throw HttpException(response)
            }
            check(response.code() in listOf(200, 201)) { "Kode respons POST tidak dikenal." }
            val created = checkNotNull(response.body()?.data) { "Respons pesanan kosong. Ulangi dengan kunci yang sama." }

            savePending(null)
            statsFresh = false
            table = ""
            portions.clear()
            detail = created
            screen = Screen.DETAIL
            info = if (response.code() == 201) {
                "HTTP 201 — Pesanan berhasil dibuat."
            } else {
                "HTTP 200 — Pesanan sudah tercatat (tidak digandakan)."
            }
        }
    }

    /** Melepas transaksi tertunda. Tidak membatalkan pesanan di server. */
    fun abandon() {
        if (busy) return
        try {
            savePending(null)
            clearMessages()
            info = "Transaksi lokal dilepas. Periksa riwayat sebelum membuat pesanan baru."
        } catch (e: Exception) {
            error = friendly(e)
        }
        notifyUi()
    }

    // ---------- Statistik ----------
    fun selectPeriod(period: `StatsPeriod.kt`) {
        if (busy) return
        statsPeriod = period
        statsRange = periodRange(period, date)
        clearMessages()
        notifyUi()
    }

    fun selectDate(newDate: LocalDate) {
        if (busy) return
        date = newDate
        statsRange = periodRange(statsPeriod, date)
        clearMessages()
        notifyUi()
    }

    fun selectCustomRange(range: DateRange) {
        if (busy) return
        statsPeriod = `StatsPeriod.kt`.CUSTOM
        statsRange = range
        date = range.start
        clearMessages()
        notifyUi()
    }

    fun cancelStats() {
        if (screen == Screen.STATS && busy) {
            info = "Pemuatan statistik dibatalkan."
            requestJob?.cancel()
        }
    }

    fun loadStats() {
        if (busy) return
        val requested = statsRange
        statsFresh = false
        statsProgress.value = "Mengambil semua halaman pesanan…"
        runRequest(again = { loadStats() }) {
            stats = hitungStatistik(api, requested.start.toString(), requested.end.toString()) { done, total ->
                statsProgress.value = "Mengambil rincian pesanan selesai: $done/$total"
            }
            statsFresh = true
        }
    }
}