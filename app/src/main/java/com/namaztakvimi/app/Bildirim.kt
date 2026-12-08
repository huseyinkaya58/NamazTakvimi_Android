package com.namaztakvimi.app

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import java.time.LocalDate

/**
 * Her vakit için iki bildirim: 15 dakika önce ve vakit girdiğinde.
 * Her seferinde yalnızca sıradaki bildirim kurulur; o çalınca bir sonrakini kurar.
 */
object Bildirim {
    val SURELER = listOf(15, 30, 45, 60)

    /** (anahtar, görünen ad, açıklama) */
    val SESLER = listOf(
        Triple("varsayilan", "Varsayılan", "Telefonun kendi bildirim sesi"),
        Triple("tini", "Tını", "İki notalı berrak ding-dong"),
        Triple("kristal", "Kristal", "Hızlı yükselen arpej"),
        Triple("uyari", "Uyarı", "Üçlü bip, iki kez – en dikkat çekici"),
    )

    private fun hamSes(ad: String): Int? = when (ad) {
        "tini" -> R.raw.tini
        "kristal" -> R.raw.kristal
        "uyari" -> R.raw.uyari
        else -> null
    }

    fun sureYazi(dk: Int) = if (dk == 60) "1 saat" else "$dk dakika"

    fun sureListesi(l: List<Int>): String {
        val y = l.sorted().map { if (it == 60) "1 saat" else "$it dk" }
        return if (y.size < 2) y.joinToString("") else y.dropLast(1).joinToString(", ") + " ve " + y.last()
    }

    private fun kanalAdi(c: Context, ses: String): String {
        if (ses == "ozel") Ayarlar(c).ozelKanal?.let { return it }
        return "vakit_$ses"
    }

    private fun sesNitelik() = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    /**
     * Telefondan seçilen sesi bildirim sesi yapar. Dosya telefonda kalır:
     * Android 10+ için telefonun "Notifications/NamazTakvimi" klasörüne kopyalanır,
     * daha eski sürümlerde seçilen dosyanın kendisi kullanılır.
     */
    fun ozelSesKaydet(c: Context, kaynak: Uri): Boolean {
        return try {
            val cr = c.contentResolver
            val ad = cr.query(kaynak, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0) else null
            } ?: "Seçilen ses"
            val sesUri: Uri = if (Build.VERSION.SDK_INT >= 29) {
                val degerler = ContentValues().apply {
                    put(MediaStore.Audio.Media.DISPLAY_NAME, "NamazTakvimi_${System.currentTimeMillis()}_$ad")
                    put(MediaStore.Audio.Media.MIME_TYPE, cr.getType(kaynak) ?: "audio/mpeg")
                    put(MediaStore.Audio.Media.RELATIVE_PATH, Environment.DIRECTORY_NOTIFICATIONS + "/NamazTakvimi")
                    put(MediaStore.Audio.Media.IS_NOTIFICATION, 1)
                    put(MediaStore.Audio.Media.IS_PENDING, 1)
                }
                val hedef = cr.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, degerler) ?: return false
                cr.openInputStream(kaynak)?.use { giris ->
                    cr.openOutputStream(hedef)?.use { cikis -> giris.copyTo(cikis) }
                } ?: return false
                cr.update(hedef, ContentValues().apply { put(MediaStore.Audio.Media.IS_PENDING, 0) }, null, null)
                hedef
            } else {
                runCatching { cr.takePersistableUriPermission(kaynak, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                c.grantUriPermission("com.android.systemui", kaynak, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                kaynak
            }

            val ayar = Ayarlar(c)
            val yonetici = c.getSystemService(NotificationManager::class.java)
            // eski özel kanal ve dosya
            ayar.ozelKanal?.let { yonetici.deleteNotificationChannel(it) }
            ayar.ozelUri?.let { eski ->
                if (Build.VERSION.SDK_INT >= 29 && eski != sesUri.toString()) runCatching { cr.delete(Uri.parse(eski), null, null) }
            }
            // Android'de kanal sesi sonradan değiştirilemez: her seçimde yeni kanal
            val kanalId = "vakit_ozel_${System.currentTimeMillis()}"
            val kanal = NotificationChannel(kanalId, "Namaz vakitleri – Seçtiğim ses", NotificationManager.IMPORTANCE_HIGH)
            kanal.setSound(sesUri, sesNitelik())
            yonetici.createNotificationChannel(kanal)

            ayar.ozelUri = sesUri.toString()
            ayar.ozelAd = ad.substringBeforeLast('.')
            ayar.ozelKanal = kanalId
            ayar.ses = "ozel"
            true
        } catch (e: Exception) {
            false
        }
    }

    /** Android'de bildirim sesi kanala bağlıdır: her ses için ayrı kanal */
    fun kanalOlustur(c: Context) {
        val yonetici = c.getSystemService(NotificationManager::class.java)
        // eski sürümlerden kalan kanallar
        val eskiler = listOf("vakit", "vakit_ney", "vakit_kudum", "vakit_tesbih", "vakit_can", "vakit_kanun") +
            listOf("hicaz", "ussak", "rast", "segah", "saba", "huseyni", "kudum", "bendir", "cagri", "zil").map { "vakit_ney_$it" }
        eskiler.forEach { yonetici.deleteNotificationChannel(it) }
        val nitelik = sesNitelik()
        for ((anahtar, ad, _) in SESLER) {
            val kanal = NotificationChannel("vakit_$anahtar", "Namaz vakitleri – $ad", NotificationManager.IMPORTANCE_HIGH)
            hamSes(anahtar)?.let { id ->
                kanal.setSound(Uri.parse("android.resource://${c.packageName}/$id"), nitelik)
            }
            yonetici.createNotificationChannel(kanal)
        }
    }

    private var calar: MediaPlayer? = null

    /** Ayarlar ekranında sesi dinletir */
    fun dinlet(c: Context, ses: String) {
        calar?.release(); calar = null
        if (ses == "ozel") {
            val uri = Ayarlar(c).ozelUri ?: return
            calar = runCatching { MediaPlayer.create(c, Uri.parse(uri)) }.getOrNull()?.apply {
                setOnCompletionListener { it.release(); if (calar === it) calar = null }
                start()
            }
            return
        }
        val id = hamSes(ses)
        if (id == null) {
            RingtoneManager.getRingtone(c, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))?.play()
            return
        }
        calar = MediaPlayer.create(c, id)?.apply {
            setOnCompletionListener { it.release(); if (calar === it) calar = null }
            start()
        }
    }

    private fun bekleyen(c: Context, baslik: String = "", metin: String = ""): PendingIntent {
        val niyet = Intent(c, AlarmAlici::class.java).putExtra("baslik", baslik).putExtra("metin", metin)
        return PendingIntent.getBroadcast(c, 1, niyet, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    fun planla(c: Context) {
        val am = c.getSystemService(AlarmManager::class.java)
        am.cancel(bekleyen(c))
        if (!Ayarlar(c).bildirim) return

        val onceler = Ayarlar(c).onceler
        val kapali = Ayarlar(c).kapaliVakitler
        val simdi = System.currentTimeMillis() + 5_000
        val bugun = LocalDate.now()
        data class Olay(val an: Long, val baslik: String, val metin: String)
        val olaylar = mutableListOf<Olay>()
        for (fark in 0L..1L) {
            VakitServisi.vakitler(c, bugun.plusDays(fark)).forEachIndexed { i, saat ->
                if (i in kapali) return@forEachIndexed // bu vakit için bildirim kapalı
                for (once in onceler) {
                    olaylar += Olay(saat - once * 60_000L,
                        "${VAKITLER[i]} vaktine ${sureYazi(once)} kaldı", "Vakit: ${Gun.saat(saat)}")
                }
                olaylar += Olay(saat, "${VAKITLER[i]} vakti girdi",
                    "Vakit: ${Gun.saat(saat)}. Kıldıktan sonra tik atmayı unutma.")
            }
        }
        val siradaki = olaylar.filter { it.an > simdi }.minByOrNull { it.an } ?: return
        val pi = bekleyen(c, siradaki.baslik, siradaki.metin)

        val tamZaman = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
        if (tamZaman) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, siradaki.an, pi)
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, siradaki.an, pi)
    }

    fun goster(c: Context, baslik: String, metin: String) {
        val acilis = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(c, kanalAdi(c, Ayarlar(c).ses))
            .setSmallIcon(R.drawable.ic_bildirim)
            .setContentTitle(baslik)
            .setContentText(metin)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(acilis)
            .build()
        val yonetici = NotificationManagerCompat.from(c)
        if (yonetici.areNotificationsEnabled()) {
            try { yonetici.notify((System.currentTimeMillis() % 100000).toInt(), n) } catch (_: SecurityException) {}
        }
    }
}

class AlarmAlici : BroadcastReceiver() {
    override fun onReceive(c: Context, intent: Intent) {
        Bildirim.kanalOlustur(c)
        val baslik = intent.getStringExtra("baslik").orEmpty()
        if (baslik.isNotEmpty() && Ayarlar(c).bildirim) {
            Bildirim.goster(c, baslik, intent.getStringExtra("metin").orEmpty())
        }
        Bildirim.planla(c)
    }
}

/** Telefon açılınca / uygulama güncellenince bildirimleri yeniden kurar */
class AcilisAlici : BroadcastReceiver() {
    override fun onReceive(c: Context, intent: Intent) {
        Bildirim.kanalOlustur(c)
        Bildirim.planla(c)
        GeriSayim.guncelle(c)
    }
}
