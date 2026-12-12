package com.namaztakvimi.app

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.*

/** Kâbe'ye yön ve uzaklık (büyük çember / en kısa yol) */
object KibleHesap {
    private const val KABE_ENLEM = 21.4225
    private const val KABE_BOYLAM = 39.8262

    /** Gerçek kuzeye göre kıble açısı (0-360°) */
    fun aci(enlem: Double, boylam: Double): Double {
        val f1 = Math.toRadians(enlem)
        val f2 = Math.toRadians(KABE_ENLEM)
        val dl = Math.toRadians(KABE_BOYLAM - boylam)
        val y = sin(dl) * cos(f2)
        val x = cos(f1) * sin(f2) - sin(f1) * cos(f2) * cos(dl)
        return (Math.toDegrees(atan2(y, x)) + 360) % 360
    }

    fun mesafeKm(enlem: Double, boylam: Double): Double {
        val a = sin(Math.toRadians(KABE_ENLEM - enlem) / 2).pow(2) +
            cos(Math.toRadians(enlem)) * cos(Math.toRadians(KABE_ENLEM)) * sin(Math.toRadians(KABE_BOYLAM - boylam) / 2).pow(2)
        return 2 * 6371 * asin(sqrt(a))
    }

    fun yonAdi(a: Double) = listOf("kuzey", "kuzeydoğu", "doğu", "güneydoğu", "güney", "güneybatı", "batı", "kuzeybatı")[((a / 45).roundToInt()) % 8]
}

/** -180..180 arası açı farkı */
private fun fark(a: Double, b: Double): Double = ((a - b + 540) % 360) - 180

@Composable
fun KibleEkrani(r: Renk, kapat: () -> Unit) {
    val c = LocalContext.current
    BackHandler(onBack = kapat)

    // Konum: önce telefonun gerçek konumu, yoksa seçili şehir
    var konum by remember { mutableStateOf(VakitServisi.koordinat(c)) }
    var konumAdi by remember { mutableStateOf(VakitServisi.konumAdi(c)) }
    LaunchedEffect(Unit) {
        if (VakitServisi.konumGuncelle(c)) {
            VakitServisi.telefonKonumu(c)?.let { konum = it; konumAdi = "Konumum" }
        } else {
            VakitServisi.telefonKonumu(c)?.let { if (VakitServisi.sehirAdi(c) == null) { konum = it; konumAdi = "Konumum" } }
        }
    }
    val kibleAci = KibleHesap.aci(konum.first, konum.second)
    val mesafe = KibleHesap.mesafeKm(konum.first, konum.second)

    // Pusula: dönme vektörü sensörü + manyetik sapma düzeltmesi (gerçek kuzey)
    var yon by remember { mutableDoubleStateOf(0.0) }
    var dogruluk by remember { mutableIntStateOf(SensorManager.SENSOR_STATUS_ACCURACY_HIGH) }
    var sensorYok by remember { mutableStateOf(false) }
    DisposableEffect(konum) {
        val sm = c.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val sensor = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val sapma = GeomagneticField(konum.first.toFloat(), konum.second.toFloat(), 0f, System.currentTimeMillis()).declination
        val matris = FloatArray(9)
        val aci = FloatArray(3)
        var yumusak: Double? = null
        val dinleyici = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                SensorManager.getRotationMatrixFromVector(matris, e.values)
                SensorManager.getOrientation(matris, aci)
                val manyetik = Math.toDegrees(aci[0].toDouble())
                val gercek = (manyetik + sapma + 360) % 360
                // titremeyi azalt: açı farkıyla yumuşat
                val y = yumusak
                yumusak = if (y == null) gercek else (y + fark(gercek, y) * 0.15 + 360) % 360
                yon = yumusak!!
            }
            override fun onAccuracyChanged(s: Sensor?, a: Int) { dogruluk = a }
        }
        if (sensor == null) sensorYok = true
        else sm.registerListener(dinleyici, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { sm.unregisterListener(dinleyici) }
    }

    val f = fark(kibleAci, yon)
    val tamam = abs(f) <= 5

    // Kıble bulununca: ses + titreşim (bir kez; 10°'den fazla uzaklaşınca tekrar)
    var haberVerildi by remember { mutableStateOf(false) }
    LaunchedEffect(tamam, abs(f) > 10) {
        if (tamam && !haberVerildi) {
            haberVerildi = true
            titret(c)
            runCatching { ToneGenerator(AudioManager.STREAM_NOTIFICATION, 90).startTone(ToneGenerator.TONE_PROP_ACK, 400) }
        }
        if (abs(f) > 10) haberVerildi = false
    }

    val yesil = r.yesil
    val tr = Locale("tr", "TR")
    Column(
        Modifier.fillMaxSize().background(r.zemin).systemBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.width(72.dp))
            Text("Kıble", color = r.murekkep, fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            TextButton(onClick = kapat, modifier = Modifier.width(72.dp)) { Text("Tamam", color = r.turkuaz, fontWeight = FontWeight.SemiBold) }
        }

        // Büyük yönlendirme yazısı
        Column(Modifier.padding(top = 4.dp).heightIn(min = 70.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            when {
                sensorYok -> Text("BU TELEFONDA PUSULA YOK", color = r.kirmizi, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
                tamam -> Text("KIBLEYE DÖNDÜNÜZ ✓", color = yesil, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
                else -> {
                    Text((if (f > 0) "Sağa dön" else "Sola dön").uppercase(tr), color = r.murekkep, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
                    Text("${abs(f).roundToInt()}°", color = r.altin, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Pusula tam ortada
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            Pusula(r, yon, kibleAci, tamam, Modifier.fillMaxWidth(0.86f).aspectRatio(1f))
        }

        if (dogruluk <= SensorManager.SENSOR_STATUS_ACCURACY_LOW && !sensorYok) {
            Text("Pusula ayarsız: telefonu havada birkaç kez 8 çizerek salla",
                color = r.kirmizi, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        }

        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BilgiKutusu(r, "Kıble açısı", "${kibleAci.roundToInt()}°", Modifier.weight(1f))
            BilgiKutusu(r, "Kâbe'ye uzaklık", "%,d km".format(tr, mesafe.roundToInt()), Modifier.weight(1f))
        }
        Text("$konumAdi · Kâbe ${KibleHesap.yonAdi(kibleAci)} yönünde", color = r.ikincil, fontSize = 12.sp,
            modifier = Modifier.padding(top = 8.dp))
        Text("Telefonu yatay tut; mıknatıs ve metalden uzak dur.", color = r.ikincil, fontSize = 12.sp,
            modifier = Modifier.padding(top = 2.dp, bottom = 16.dp))
    }
}

@Composable
private fun BilgiKutusu(r: Renk, baslik: String, deger: String, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(12.dp)).background(r.kagit).padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Text(baslik, color = r.ikincil, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Text(deger, color = r.altin, fontSize = 22.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun Pusula(r: Renk, yon: Double, kibleAci: Double, tamam: Boolean, modifier: Modifier) {
    val yesil = r.yesil
    Canvas(modifier) {
        val w = size.minDimension
        val m = center
        val R = w * 0.40f                 // halka yarıçapı
        val ok = if (tamam) yesil else r.altin

        // kıbleye dönünce dış yeşil halka
        if (tamam) drawCircle(yesil, radius = R + w * 0.07f, center = m, style = Stroke(w * 0.014f))

        rotate(-yon.toFloat(), m) {
            drawCircle(r.kagit, radius = R, center = m)
            drawCircle(r.altin, radius = R, center = m, style = Stroke(w * 0.01f))
            // çentikler
            for (i in 0 until 72) {
                val a = Math.toRadians(i * 5.0)
                val buyuk = i % 18 == 0
                val ic = R - if (buyuk) w * 0.06f else if (i % 2 == 1) w * 0.027f else w * 0.04f
                drawLine(if (buyuk) r.murekkep else r.ikincil,
                    Offset(m.x + R * sin(a).toFloat(), m.y - R * cos(a).toFloat()),
                    Offset(m.x + ic * sin(a).toFloat(), m.y - ic * cos(a).toFloat()),
                    strokeWidth = if (buyuk) w * 0.008f else w * 0.005f)
            }
            // yön harfleri
            val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                textSize = w * 0.075f; textAlign = android.graphics.Paint.Align.CENTER
                typeface = android.graphics.Typeface.DEFAULT_BOLD
            }
            listOf("K" to 0.0, "D" to 90.0, "G" to 180.0, "B" to 270.0).forEach { (h, a) ->
                rotate(a.toFloat(), m) {
                    p.color = (if (h == "K") r.turkuaz else r.murekkep).toArgb()
                    drawContext.canvas.nativeCanvas.drawText(h, m.x, m.y - R + w * 0.13f, p)
                }
            }
            // Kâbe ve ona giden kesik çizgi
            rotate(kibleAci.toFloat(), m) {
                drawLine(ok, m, Offset(m.x, m.y - R + w * 0.07f), strokeWidth = w * 0.01f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(w * 0.02f, w * 0.02f)))
                kabe(Offset(m.x, m.y - R), w * 0.15f, r)
            }
        }
        // sabit üst işaret (telefonun baktığı yön)
        val ust = m.y - R - w * 0.12f
        val ucgen = Path().apply {
            moveTo(m.x, ust); lineTo(m.x - w * 0.035f, ust + w * 0.05f); lineTo(m.x + w * 0.035f, ust + w * 0.05f); close()
        }
        drawPath(ucgen, r.turkuaz)
        drawCircle(r.altin, radius = w * 0.017f, center = m)
    }
}

private fun DrawScope.kabe(merkez: Offset, boy: Float, r: Renk) {
    val sol = merkez.x - boy / 2
    val ust = merkez.y - boy / 2
    drawRoundRect(Color(0xFF151515), Offset(sol, ust), Size(boy, boy),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(boy * 0.09f))
    drawRoundRect(r.altin, Offset(sol, ust), Size(boy, boy),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(boy * 0.09f), style = Stroke(boy * 0.06f))
    drawRect(r.altin, Offset(sol, ust + boy * 0.22f), Size(boy, boy * 0.15f))           // kuşak
    drawRect(r.altin.copy(alpha = 0.85f), Offset(merkez.x - boy * 0.14f, ust + boy * 0.58f), Size(boy * 0.28f, boy * 0.42f)) // kapı
}

private fun titret(c: Context) {
    val v: Vibrator? = if (Build.VERSION.SDK_INT >= 31)
        (c.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
    else @Suppress("DEPRECATION") (c.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator)
    runCatching { v?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 60, 60, 120), -1)) }
}

/** Üst çubuktaki küçük pusula simgesi */
@Composable
fun PusulaSimgesi(renk: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(22.dp)) {
        val w = size.minDimension
        drawCircle(renk, radius = w * 0.44f, center = center, style = Stroke(w * 0.08f))
        val p = Path().apply {
            moveTo(center.x, center.y - w * 0.28f); lineTo(center.x + w * 0.11f, center.y)
            lineTo(center.x, center.y + w * 0.28f); lineTo(center.x - w * 0.11f, center.y); close()
        }
        drawPath(p, renk)
    }
}
