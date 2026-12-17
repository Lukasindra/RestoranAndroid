package id.ac.restoran

import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

/** Kontrak REST API restoran (jalur relatif terhadap BASE_URL). */
interface RestoranApi {
    @GET("menu.php")
    suspend fun menu(): Envelope<List<Makanan>>

    /** Daftar pesanan; sebelum = cursor halaman, tanggal_awal/akhir = filter hari (WIB). */
    @GET("pesanan.php")
    suspend fun daftar(
        @Query("sebelum") sebelum: String? = null,
        @Query("tanggal_awal") awal: String? = null,
        @Query("tanggal_akhir") akhir: String? = null,
    ): Halaman

    @GET("pesanan.php")
    suspend fun detail(@Query("id") id: String): Envelope<Detail>

    /** Response dibungkus agar kode HTTP 201 (baru) dan 200 (ulangan) bisa dibedakan. */
    @POST("pesanan.php")
    suspend fun buat(
        @Header("Idempotency-Key") key: String,
        @Body body: PesananRequest,
    ): Response<Envelope<Detail>>

    @PATCH("pesanan.php")
    suspend fun ubah(
        @Query("id") id: String,
        @Body body: StatusRequest,
    ): Envelope<Detail>
}

fun buatApi(baseUrl: String = BuildConfig.BASE_URL, auth: () -> String? = { null }): RestoranApi {
    val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        // Jangan ikuti redirect dan jangan kirim ulang otomatis: POST tidak boleh terkirim diam-diam dua kali.
        .followRedirects(false)
        .followSslRedirects(false)
        .retryOnConnectionFailure(false)
        .addInterceptor { chain ->
            val request = chain.request().newBuilder().header("Accept", "application/json")
            auth()?.let { request.header("Authorization", it) }
            chain.proceed(request.build())
        }
        .build()

    return Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(http)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(RestoranApi::class.java)
}

private val STATUS_VALID = listOf("baru", "diproses", "selesai", "dibatalkan")

/**
 * Statistik rentang tanggal inklusif (WIB). Alurnya:
 * 1. Ambil semua halaman daftar untuk tanggal itu (filter dikerjakan server).
 * 2. Simpan per ID supaya tiap pesanan hanya dihitung sekali.
 * 3. Hitung jumlah per status dari daftar.
 * 4. Daftar TIDAK memuat total, jadi ambil detail hanya untuk pesanan "selesai" lalu jumlahkan.
 * Jika salah satu langkah gagal, fungsi melempar error sehingga hasil parsial tidak ditampilkan.
 */
suspend fun hitungStatistik(api: RestoranApi, tanggal: String, tanggalAkhir: String = tanggal,
                            progress: (Int, Int) -> Unit = { _, _ -> }): Statistik {
    require(!java.time.LocalDate.parse(tanggalAkhir).isBefore(java.time.LocalDate.parse(tanggal))) {
        "Tanggal akhir tidak boleh sebelum tanggal awal."
    }
    // Langkah 1-2: ikuti cursor sampai habis, dengan pengaman cursor berulang.
    val orders = linkedMapOf<String, Ringkasan>()
    val cursors = hashSetOf<String>()
    var cursor: String? = null
    do {
        val page = api.daftar(cursor, tanggal, tanggalAkhir)
        page.data.forEach { orders.putIfAbsent(it.id, it) }
        cursor = page.sebelum_berikutnya
        check(cursor == null || cursors.add(cursor)) { "Cursor halaman berulang. Statistik belum lengkap." }
    } while (cursor != null)

    // Langkah 3: jumlah per status.
    val counts = orders.values.groupingBy { it.status }.eachCount()
    check(counts.keys.all { it in STATUS_VALID }) { "Status pesanan tidak dikenal." }

    // Langkah 4: total nilai hanya dari pesanan selesai (tipe Long, addExact mencegah overflow diam-diam).
    var total = 0L
    val selesai = orders.values.filter { it.status == "selesai" }
    progress(0, selesai.size)
    for ((index, order) in selesai.withIndex()) {
        val detail = api.detail(order.id).data
        check(detail.id == order.id && detail.status == "selesai") { "Data pesanan berubah. Muat ulang statistik." }
        total = Math.addExact(total, detail.total_rupiah)
        progress(index + 1, selesai.size)
    }

    return Statistik(
        tanggal = tanggal,
        total = orders.size,
        baru = counts["baru"] ?: 0,
        diproses = counts["diproses"] ?: 0,
        selesai = counts["selesai"] ?: 0,
        dibatalkan = counts["dibatalkan"] ?: 0,
        pendapatan = total,
        tanggalAkhir = tanggalAkhir,
    )
}