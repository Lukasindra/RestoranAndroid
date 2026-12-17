package id.ac.restoran

// Nama field sengaja sama dengan JSON server (snake_case) agar Gson memetakannya otomatis.

// ---- Data dari server ----
data class Makanan(
    val kode_makanan: String,
    val nama_makanan: String,
    val harga_rupiah: Long,
)

/** Pembungkus respons: server selalu mengirim {"data": ...}. */
data class Envelope<T>(val data: T)

/** Satu baris di daftar pesanan. Perhatikan: tidak ada items dan total di sini. */
data class Ringkasan(
    val id: String,
    val nomor_meja: Int,
    val status: String,
    val dibuat_pada: String,
)

/** Satu halaman riwayat; sebelum_berikutnya = cursor halaman berikutnya (null bila habis). */
data class Halaman(
    val data: List<Ringkasan>,
    val sebelum_berikutnya: String?,
)

data class ItemDetail(
    val kode_makanan: String,
    val nama_makanan: String,
    val harga_satuan_rupiah: Long,
    val jumlah_porsi: Int,
    val subtotal_rupiah: Long,
)

data class Detail(
    val id: String,
    val nomor_meja: Int,
    val status: String,
    val dibuat_pada: String,
    val items: List<ItemDetail>,
    val total_rupiah: Long,
)

// ---- Data yang dikirim ke server ----
data class ItemRequest(val kode_makanan: String, val jumlah_porsi: Int)

data class PesananRequest(val nomor_meja: Int, val items: List<ItemRequest>)

data class StatusRequest(val status: String)

// ---- Data milik aplikasi ----
/** Transaksi POST yang disimpan lokal: kunci + isi harus sama persis saat dikirim ulang. */
data class Pending(val key: String, val body: PesananRequest)

data class Statistik(
    val tanggal: String,
    val total: Int,
    val baru: Int,
    val diproses: Int,
    val selesai: Int,
    val dibatalkan: Int,
    val pendapatan: Long,
    val tanggalAkhir: String = tanggal,
)

// ---- Aturan bisnis ----

/** Alur status dari server: baru -> diproses -> selesai, atau baru -> dibatalkan. */
fun tujuanStatus(status: String): List<String> = when (status) {
    "baru" -> listOf("diproses", "dibatalkan")
    "diproses" -> listOf("selesai")
    else -> emptyList()
}

/**
 * Memvalidasi input pelayan SEBELUM request dikirim.
 * Meja 1-999, porsi 1-999, jumlah jenis makanan 1-50. Porsi kosong atau 0 = tidak dipesan.
 * Hasilnya diurutkan menurut kode agar isi permintaan selalu sama untuk pesanan yang sama.
 */
fun validasiPesanan(meja: String, porsi: Map<String, String>): PesananRequest {
    val nomor = meja.trim().toIntOrNull()
    require(nomor != null && nomor in 1..999) { "Nomor meja harus 1–999." }

    val dipilih = porsi.filterValues { it.isNotBlank() && it.trim() != "0" }
    val items = dipilih.map { (kode, teks) ->
        val n = teks.trim().toIntOrNull()
        require(n != null && n in 1..999) { "Porsi $kode harus 1–999 (atau kosong/0 jika tidak dipesan)." }
        ItemRequest(kode, n)
    }.sortedBy { it.kode_makanan }

    require(items.size in 1..50) { "Pilih 1–50 jenis makanan." }
    return PesananRequest(nomor, items)
}