package id.ac.restoran

import kotlinx.coroutines.runBlocking
import okhttp3.Credentials
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RestoranTest {

    @Test
    fun validasiDanStatus() {
        val body = validasiPesanan("5", mapOf("M02" to "0", "M01" to "2"))
        assertEquals(PesananRequest(5, listOf(ItemRequest("M01", 2))), body)

        assertTrue(runCatching { validasiPesanan("0", mapOf("M01" to "2")) }.isFailure)
        assertTrue(runCatching { validasiPesanan("1", mapOf("M01" to "1000")) }.isFailure)
        assertTrue(runCatching { validasiPesanan("1", emptyMap()) }.isFailure)

        assertEquals(listOf("diproses", "dibatalkan"), tujuanStatus("baru"))
        assertEquals(listOf("selesai"), tujuanStatus("diproses"))
        assertTrue(tujuanStatus("selesai").isEmpty())
        assertTrue(tujuanStatus("dibatalkan").isEmpty())
    }

    @Test
    fun statistikPaginationDanDetail() = runBlocking {
        MockWebServer().use { server ->
            server.enqueue(
                json(
                    """{"data":[{"id":"9","nomor_meja":1,"status":"selesai","dibuat_pada":"2026-11-30T01:00:00Z"},{"id":"8","nomor_meja":2,"status":"baru","dibuat_pada":"2026-11-30T01:00:00Z"}],"sebelum_berikutnya":"8"}""",
                ),
            )
            server.enqueue(
                json(
                    """{"data":[{"id":"8","nomor_meja":2,"status":"baru","dibuat_pada":"2026-11-30T01:00:00Z"},{"id":"7","nomor_meja":3,"status":"dibatalkan","dibuat_pada":"2026-11-30T01:00:00Z"}],"sebelum_berikutnya":null}""",
                ),
            )
            server.enqueue(
                json(
                    """{"data":{"id":"9","nomor_meja":1,"status":"selesai","dibuat_pada":"2026-11-30T01:00:00Z","items":[],"total_rupiah":44000}}""",
                ),
            )
            val api = buatApi(server.url("/api_restoran/").toString())

            val hasil = hitungStatistik(api, "2026-11-30")
            assertEquals(Statistik("2026-11-30", 3, 1, 0, 1, 1, 44000), hasil)

            val first = server.takeRequest()
            assertNull(first.getHeader("Authorization"))
            assertEquals("2026-11-30", first.requestUrl?.queryParameter("tanggal_awal"))
            assertEquals("2026-11-30", first.requestUrl?.queryParameter("tanggal_akhir"))
            assertEquals("8", server.takeRequest().requestUrl?.queryParameter("sebelum"))
            assertEquals("9", server.takeRequest().requestUrl?.queryParameter("id"))
        }
    }

    @Test
    fun postKunciDanBodySama() = runBlocking {
        MockWebServer().use { server ->
            val reply = """{"data":{"id":"12","nomor_meja":5,"status":"baru","dibuat_pada":"2026-11-30T01:00:00Z","items":[],"total_rupiah":44000}}"""
            server.enqueue(json(reply).setResponseCode(201))
            server.enqueue(json(reply))
            val api = buatApi(server.url("/api_restoran/").toString())
            val body = PesananRequest(5, listOf(ItemRequest("M01", 2)))

            val a = api.buat("key-1", body)
            val b = api.buat("key-1", body)
            assertEquals(201, a.code())
            assertEquals(200, b.code())
            assertEquals(a.body()?.data?.id, b.body()?.data?.id)

            val first = server.takeRequest()
            val second = server.takeRequest()
            assertEquals("POST", first.method)
            assertEquals("key-1", first.getHeader("Idempotency-Key"))
            assertEquals(first.getHeader("Idempotency-Key"), second.getHeader("Idempotency-Key"))
            assertEquals(first.body.readUtf8(), second.body.readUtf8())
        }
    }

    @Test
    fun statistikKosongDanGagal() = runBlocking {
        MockWebServer().use { server ->
            server.enqueue(json("""{"data":[],"sebelum_berikutnya":null}"""))
            server.enqueue(json("""{"pesan":"Kesalahan server."}""").setResponseCode(500))
            val api = buatApi(server.url("/api_restoran/").toString())

            assertEquals(Statistik("2026-11-29", 0, 0, 0, 0, 0, 0), hitungStatistik(api, "2026-11-29"))
            assertTrue(runCatching { hitungStatistik(api, "2026-11-30") }.isFailure)
        }
    }

    @Test
    fun headerBasicAuthTerkirim() = runBlocking {
        MockWebServer().use { server ->
            server.enqueue(json("""{"data":[]}"""))
            val api = buatApi(server.url("/api_restoran/").toString()) { Credentials.basic("pelayan", "rahasia") }

            api.menu()

            val request = server.takeRequest()
            assertEquals("Basic cGVsYXlhbjpyYWhhc2lh", request.getHeader("Authorization"))
            assertEquals("/api_restoran/menu.php", request.path)
        }
    }

    private fun json(body: String) = MockResponse().setHeader("Content-Type", "application/json").setBody(body)
}
