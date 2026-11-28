package com.namaztakvimi.app

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.graphics.drawable.IconCompat
import kotlin.math.ceil

/**
 * Vakte 60 dakika kala durum çubuğunun sol üstünde (saatin yanında) kalan dakikayı
 * gösteren kalıcı, sessiz simge. Ekrana açılır bildirim gelmez, ses çalmaz.
 * Her dakika güncellenir, vakit girince kalkar.
 */
object GeriSayim {
    private const val KANAL = "geri_sayim"
    private const val BILDIRIM_ID = 7777
    private const val YESIL = 0xFF30D158.toInt()

    fun kanalOlustur(c: Context) {
        // IMPORTANCE_LOW: durum çubuğunda simge görünür, ama ses/titreşim/açılır pencere yok
        val kanal = NotificationChannel(KANAL, "Sol üstte geri sayım", NotificationManager.IMPORTANCE_LOW).apply {
            description = "Vakte 60 dakika kala kalan dakikayı durum çubuğunda gösterir"
            setShowBadge(false)
            enableVibration(false)
            setSound(null, null)
        }
        c.getSystemService(NotificationManager::class.java).createNotificationChannel(kanal)
    }

    private fun bekleyen(c: Context): PendingIntent =
        PendingIntent.getBroadcast(c, 2, Intent(c, GeriSayimAlici::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    fun guncelle(c: Context) {
        kanalOlustur(c)
        val am = c.getSystemService(AlarmManager::class.java)
        val yonetici = NotificationManagerCompat.from(c)
        am.cancel(bekleyen(c))

        if (!Ayarlar(c).geriSayim) {
            yonetici.cancel(BILDIRIM_ID)
            return
        }

        val simdi = System.currentTimeMillis()
        val s = VakitServisi.siradaki(c, simdi)
        val dk = ceil((s.saat - simdi) / 60_000.0).toInt().coerceAtLeast(1)

        val sonrakiGuncelleme: Long
        if (dk <= 60) {
            goster(c, dk, VAKITLER[s.indeks], Gun.saat(s.saat))
            // kalan dakika bir azaldığı an tekrar güncelle
            sonrakiGuncelleme = s.saat - (dk - 1) * 60_000L
        } else {
            yonetici.cancel(BILDIRIM_ID)
            sonrakiGuncelleme = s.saat - 60 * 60_000L
        }

        val zaman = maxOf(sonrakiGuncelleme, simdi + 1_000)
        val tam = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
        if (tam) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, zaman, bekleyen(c))
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, zaman, bekleyen(c))
    }

    private fun goster(c: Context, dk: Int, vakit: String, saat: String) {
        val yonetici = NotificationManagerCompat.from(c)
        if (!yonetici.areNotificationsEnabled()) return
        val acilis = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(c, KANAL)
            .setSmallIcon(IconCompat.createWithBitmap(kucukSimge(dk)))
            .setLargeIcon(buyukSimge(dk))
            .setColor(YESIL)
            .setContentTitle("$vakit vaktine $dk dk kaldı")
            .setContentText("$vakit $saat")
            .setProgress(60, 60 - dk, false)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(acilis)
            .build()
        try { yonetici.notify(BILDIRIM_ID, n) } catch (_: SecurityException) {}
    }

    /** Durum çubuğu simgesi: dolu kutu, rakam oyulmuş (Android rengi kendisi verir) */
    private fun kucukSimge(dk: Int): Bitmap {
        val b = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
        val cv = Canvas(b)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        cv.drawRoundRect(RectF(2f, 14f, 94f, 82f), 16f, 16f, p)
        p.xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        p.textAlign = Paint.Align.CENTER
        p.textSize = if (dk >= 10) 54f else 60f
        val y = 48f - (p.descent() + p.ascent()) / 2
        cv.drawText(dk.toString(), 48f, y, p)
        return b
    }

    /** Bildirim panelindeki büyük simge: yeşil kutu, beyaz rakam */
    private fun buyukSimge(dk: Int): Bitmap {
        val b = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888)
        val cv = Canvas(b)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = YESIL }
        cv.drawRoundRect(RectF(0f, 0f, 128f, 128f), 32f, 32f, p)
        p.color = Color.WHITE
        p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        p.textAlign = Paint.Align.CENTER
        p.textSize = 60f
        val y = 64f - (p.descent() + p.ascent()) / 2
        cv.drawText(dk.toString(), 64f, y, p)
        return b
    }
}

class GeriSayimAlici : BroadcastReceiver() {
    override fun onReceive(c: Context, intent: Intent) {
        GeriSayim.guncelle(c)
    }
}
