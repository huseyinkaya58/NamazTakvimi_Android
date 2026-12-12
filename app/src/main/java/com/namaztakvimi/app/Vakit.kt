package com.namaztakvimi.app

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.ZoneId
import kotlin.coroutines.resume
import kotlin.math.*

data class Sehir(val ad: String, val enlem: Double, val boylam: Double)

/** İnternet yokken namaz vakti hesabı (Diyanet yöntemi: imsak 18°, yatsı 17°, temkin dakikaları) */
object VakitHesap {
    private fun rad(d: Double) = d * PI / 180
    private fun deg(r: Double) = r * 180 / PI
    private fun dsin(d: Double) = sin(rad(d))
    private fun dcos(d: Double) = cos(rad(d))
    private fun dtan(d: Double) = tan(rad(d))
    private fun dasin(x: Double) = deg(asin(x))
    private fun dacos(x: Double) = deg(acos(x.coerceIn(-1.0, 1.0)))
    private fun datan2(y: Double, x: Double) = deg(atan2(y, x))
    private fun dacot(x: Double) = deg(atan(1 / x))
    private fun duzelt(a: Double, b: Double): Double {
        val r = a - b * floor(a / b)
        return if (r < 0) r + b else r
    }

    private fun julian(yy: Int, mm: Int, d: Int): Double {
        var y = yy; var m = mm
        if (m <= 2) { y -= 1; m += 12 }
        val a = floor(y / 100.0)
        val b = 2 - a + floor(a / 4)
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + d + b - 1524.5
    }

    private fun gunes(jd: Double): Pair<Double, Double> {
        val d = jd - 2451545
        val g = duzelt(357.529 + 0.98560028 * d, 360.0)
        val q = duzelt(280.459 + 0.98564736 * d, 360.0)
        val l = duzelt(q + 1.915 * dsin(g) + 0.020 * dsin(2 * g), 360.0)
        val e = 23.439 - 0.00000036 * d
        val ra = duzelt(datan2(dcos(e) * dsin(l), dcos(l)) / 15, 24.0)
        return Pair(dasin(dsin(e) * dsin(l)), q / 15 - ra)
    }

    /** [Sabah, Öğle, İkindi, Akşam, Yatsı] epoch milisaniye */
    fun hesapla(tarih: LocalDate, lat: Double, lng: Double): List<Long> {
        val jd = julian(tarih.year, tarih.monthValue, tarih.dayOfMonth) - lng / (15 * 24)
        val gunBasi = tarih.atStartOfDay(ZoneId.systemDefault())
        val tz = gunBasi.plusHours(12).offset.totalSeconds / 3600.0

        fun ogle(t: Double) = duzelt(12 - gunes(jd + t).second, 24.0)
        fun aci(a: Double, t: Double, once: Boolean): Double {
            val (egim, _) = gunes(jd + t)
            val fark = dacos((-dsin(a) - dsin(egim) * dsin(lat)) / (dcos(egim) * dcos(lat))) / 15
            return ogle(t) + if (once) -fark else fark
        }
        fun ikindi(t: Double): Double {
            val (egim, _) = gunes(jd + t)
            return aci(-dacot(1 + dtan(abs(lat - egim))), t, false)
        }

        val saatler = listOf(aci(18.0, 5.0 / 24, true), ogle(12.0 / 24), ikindi(13.0 / 24),
            aci(0.833, 18.0 / 24, false), aci(17.0, 18.0 / 24, false))
        val temkin = listOf(0.0, 5.0, 4.0, 7.0, 0.0)
        val bas = gunBasi.toInstant().toEpochMilli()
        return saatler.mapIndexed { i, h ->
            val dakika = ((h + tz - lng / 15) * 60 + temkin[i]).roundToLong()
            bas + dakika * 60_000
        }
    }
}

/**
 * Namaz vakitleri:
 * 1) İnternet varsa Diyanet yöntemiyle (Aladhan, method=13) indirilir ve kaydedilir.
 * 2) Yoksa telefonda hesaplanır.
 * Konum: telefonun konumu ya da seçilen şehir.
 */
object VakitServisi {
    val sehirler = listOf(
        Sehir("Adana", 37.00, 35.32), Sehir("Ankara", 39.93, 32.86), Sehir("Antalya", 36.90, 30.70),
        Sehir("Aydın", 37.85, 27.84), Sehir("Balıkesir", 39.65, 27.88), Sehir("Bolu", 40.73, 31.61),
        Sehir("Bursa", 40.19, 29.06), Sehir("Çanakkale", 40.15, 26.41), Sehir("Denizli", 37.78, 29.09),
        Sehir("Diyarbakır", 37.91, 40.24), Sehir("Edirne", 41.68, 26.56), Sehir("Elazığ", 38.67, 39.22),
        Sehir("Erzurum", 39.90, 41.27), Sehir("Eskişehir", 39.78, 30.52), Sehir("Gaziantep", 37.07, 37.38),
        Sehir("Hatay", 36.20, 36.16), Sehir("İstanbul", 41.01, 28.98), Sehir("İzmir", 38.42, 27.14),
        Sehir("Kahramanmaraş", 37.58, 36.94), Sehir("Kayseri", 38.73, 35.48), Sehir("Kocaeli", 40.77, 29.94),
        Sehir("Konya", 37.87, 32.48), Sehir("Malatya", 38.35, 38.31), Sehir("Manisa", 38.61, 27.43),
        Sehir("Mardin", 37.31, 40.74), Sehir("Mersin", 36.81, 34.64), Sehir("Muğla", 37.21, 28.36),
        Sehir("Rize", 41.02, 40.52), Sehir("Sakarya", 40.78, 30.40), Sehir("Samsun", 41.29, 36.33),
        Sehir("Sivas", 39.75, 37.02), Sehir("Şanlıurfa", 37.16, 38.79), Sehir("Tekirdağ", 40.98, 27.51),
        Sehir("Trabzon", 41.00, 39.72), Sehir("Van", 38.49, 43.38), Sehir("Zonguldak", 41.45, 31.79),
    )

    private fun prefs(c: Context) = c.getSharedPreferences("vakit", Context.MODE_PRIVATE)

    /** null = telefonun konumu */
    fun sehirAdi(c: Context): String? = prefs(c).getString("sehir", null)

    fun sehirSec(c: Context, ad: String?) {
        prefs(c).edit().apply { if (ad == null) remove("sehir") else putString("sehir", ad) }.apply()
    }

    private fun konum(c: Context): Pair<Double, Double>? {
        val p = prefs(c)
        if (!p.contains("lat")) return null
        return Pair(p.getFloat("lat", 0f).toDouble(), p.getFloat("lng", 0f).toDouble())
    }

    /** Telefonun en son alınan gerçek konumu (şehir seçiminden bağımsız) */
    fun telefonKonumu(c: Context): Pair<Double, Double>? = konum(c)

    fun konumAdi(c: Context): String = sehirAdi(c) ?: if (konum(c) == null) "İstanbul" else "Konumum"

    fun koordinat(c: Context): Pair<Double, Double> {
        sehirAdi(c)?.let { ad -> sehirler.firstOrNull { it.ad == ad }?.let { return Pair(it.enlem, it.boylam) } }
        return konum(c) ?: Pair(41.01, 28.98)
    }

    private fun anahtar(c: Context, d: LocalDate): String {
        val (a, b) = koordinat(c)
        return "v|${Gun.anahtar(d)}|%.2f,%.2f".format(java.util.Locale.US, a, b)
    }

    /** [Sabah, Öğle, İkindi, Akşam, Yatsı] epoch milisaniye */
    fun vakitler(c: Context, d: LocalDate): List<Long> {
        prefs(c).getString(anahtar(c, d), null)?.let { s ->
            val l = s.split(",").mapNotNull { it.toLongOrNull() }
            if (l.size == 5) return l
        }
        val (a, b) = koordinat(c)
        return VakitHesap.hesapla(d, a, b)
    }

    data class Siradaki(val indeks: Int, val saat: Long, val yarin: Boolean)

    fun siradaki(c: Context, simdi: Long = System.currentTimeMillis()): Siradaki {
        val bugun = LocalDate.now()
        val v = vakitler(c, bugun)
        val i = v.indexOfFirst { it > simdi }
        if (i >= 0) return Siradaki(i, v[i], false)
        return Siradaki(0, vakitler(c, bugun.plusDays(1))[0], true)
    }

    /** İnternetten indir (zaten kayıtlıysa bir şey yapmaz). true = yeni veri geldi */
    suspend fun indir(c: Context, d: LocalDate): Boolean = withContext(Dispatchers.IO) {
        val k = anahtar(c, d)
        if (prefs(c).contains(k)) return@withContext false
        val (a, b) = koordinat(c)
        try {
            val tarih = "%02d-%02d-%04d".format(d.dayOfMonth, d.monthValue, d.year)
            val url = URL("https://api.aladhan.com/v1/timings/$tarih?latitude=$a&longitude=$b&method=13")
            val baglanti = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000; readTimeout = 8000
            }
            val metin = baglanti.inputStream.bufferedReader().use { it.readText() }
            baglanti.disconnect()
            val t = JSONObject(metin).getJSONObject("data").getJSONObject("timings")
            val bas = d.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            val sonuc = listOf("Fajr", "Dhuhr", "Asr", "Maghrib", "Isha").map { ad ->
                val p = t.getString(ad).take(5).split(":")
                bas + (p[0].toInt() * 60 + p[1].toInt()) * 60_000L
            }
            prefs(c).edit().putString(k, sonuc.joinToString(",")).apply()
            true
        } catch (e: Exception) {
            false
        }
    }

    /** Telefonun konumunu al ve kaydet. true = konum alındı */
    @SuppressLint("MissingPermission")
    suspend fun konumGuncelle(c: Context): Boolean {
        if (ContextCompat.checkSelfPermission(c, Manifest.permission.ACCESS_COARSE_LOCATION)
            != PackageManager.PERMISSION_GRANTED) return false
        val lm = c.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val saglayicilar = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER, LocationManager.PASSIVE_PROVIDER)
            .filter { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) }

        var loc: Location? = saglayicilar.firstNotNullOfOrNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
        if (loc == null && saglayicilar.isNotEmpty()) {
            loc = withTimeoutOrNull(20_000) {
                suspendCancellableCoroutine<Location?> { devam ->
                    val saglayici = saglayicilar.first()
                    if (Build.VERSION.SDK_INT >= 30) {
                        lm.getCurrentLocation(saglayici, null, c.mainExecutor) { l -> if (devam.isActive) devam.resume(l) }
                    } else {
                        @Suppress("DEPRECATION")
                        lm.requestSingleUpdate(saglayici, LocationListener { l -> if (devam.isActive) devam.resume(l) }, Looper.getMainLooper())
                    }
                }
            }
        }
        val l = loc ?: return false
        prefs(c).edit().putFloat("lat", l.latitude.toFloat()).putFloat("lng", l.longitude.toFloat()).apply()
        return true
    }
}
