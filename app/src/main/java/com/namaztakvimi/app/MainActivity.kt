package com.namaztakvimi.app

import android.Manifest
import android.app.Activity
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.max

// ---------- Renkler ----------

data class Renk(
    val zemin: Color, val kagit: Color, val murekkep: Color, val ikincil: Color,
    val altin: Color, val turkuaz: Color, val turkuazKoyu: Color, val ayirac: Color,
    val ayetZemin: Color, val ayetEtiket: Color, val bantYazi: Color,
    val yesil: Color, val kirmizi: Color, val acik: Boolean,
)

val KoyuRenk = Renk(
    zemin = Color(0xFF0C1619), kagit = Color(0xFF16242A), murekkep = Color(0xFFF1ECE2), ikincil = Color(0xFF8E8E93),
    altin = Color(0xFFC9A45A), turkuaz = Color(0xFF3A9D8F), turkuazKoyu = Color(0xFF1F6B62), ayirac = Color(0xFF25363C),
    ayetZemin = Color(0xFF2A2418), ayetEtiket = Color(0xFFD9A94A), bantYazi = Color(0xFFF6E3B4),
    yesil = Color(0xFF30D158), kirmizi = Color(0xFFD63A3D), acik = false,
)

val AcikRenk = Renk(
    zemin = Color(0xFFF3EAD8), kagit = Color(0xFFFFFDF7), murekkep = Color(0xFF2A2118), ikincil = Color(0xFF8E8E93),
    altin = Color(0xFFA8822F), turkuaz = Color(0xFF1F6B62), turkuazKoyu = Color(0xFF134A44), ayirac = Color(0xFFECE3D1),
    ayetZemin = Color(0xFFFBF3E4), ayetEtiket = Color(0xFF9A6B17), bantYazi = Color(0xFFF6E3B4),
    yesil = Color(0xFF34C759), kirmizi = Color(0xFFE5383B), acik = true,
)

// ---------- Etkinlik ----------

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Bildirim.kanalOlustur(this)
        GeriSayim.kanalOlustur(this)
        setContent { Uygulama() }
    }

    override fun onResume() {
        super.onResume()
        GeriSayim.guncelle(this)
    }
}

// ---------- Ana ekran ----------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Uygulama() {
    val c = LocalContext.current
    val ayarlar = remember { Ayarlar(c) }
    val kayitlar = remember { Kayitlar(c) }
    val kapsam = rememberCoroutineScope()

    var acikTema by remember { mutableStateOf(ayarlar.acikTema) }
    var bildirimAcik by remember { mutableStateOf(ayarlar.bildirim) }
    var geriSayimAcik by remember { mutableStateOf(ayarlar.geriSayim) }
    var kapaliVakitler by remember { mutableStateOf(ayarlar.kapaliVakitler) }
    var bildirimSesi by remember { mutableStateOf(ayarlar.ses) }
    var ozelSesAd by remember { mutableStateOf(ayarlar.ozelAd) }
    var onceler by remember { mutableStateOf(ayarlar.onceler) }
    var surum by remember { mutableIntStateOf(0) } // kayıt ya da vakit değişince artar
    var gun by remember { mutableStateOf(LocalDate.now()) }
    var simdi by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var tarihSec by remember { mutableStateOf(false) }
    var ayarlarAcik by remember { mutableStateOf(false) }
    var sehirAcik by remember { mutableStateOf(false) }
    var kibleAcik by remember { mutableStateOf(false) }

    val r = if (acikTema) AcikRenk else KoyuRenk
    val bugun = LocalDate.now()

    // Durum çubuğu simgeleri temaya uysun
    val view = LocalView.current
    SideEffect {
        val w = (view.context as Activity).window
        WindowCompat.getInsetsController(w, view).apply {
            isAppearanceLightStatusBars = acikTema
            isAppearanceLightNavigationBars = acikTema
        }
    }

    suspend fun yukle() {
        val b = LocalDate.now()
        var degisti = false
        for (d in listOf(b, b.plusDays(1), gun)) if (VakitServisi.indir(c, d)) degisti = true
        if (degisti) surum++
        Bildirim.planla(c)
        GeriSayim.guncelle(c)
    }

    val izin = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        kapsam.launch {
            if (VakitServisi.sehirAdi(c) == null && VakitServisi.konumGuncelle(c)) surum++
            yukle()
        }
    }

    // Telefondan ses seç (dosya telefonda kalır)
    val dosyaSecici = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            if (Bildirim.ozelSesKaydet(c, uri)) {
                bildirimSesi = "ozel"
                ozelSesAd = ayarlar.ozelAd
                Bildirim.planla(c)
                Bildirim.dinlet(c, "ozel")
            } else {
                Toast.makeText(c, "Bu ses dosyası kullanılamadı", Toast.LENGTH_LONG).show()
            }
        }
    }

    LaunchedEffect(Unit) {
        val liste = mutableListOf(Manifest.permission.ACCESS_COARSE_LOCATION)
        if (Build.VERSION.SDK_INT >= 33) liste += Manifest.permission.POST_NOTIFICATIONS
        yukle()
        izin.launch(liste.toTypedArray())
    }
    LaunchedEffect(gun, surum) { if (VakitServisi.indir(c, gun)) surum++ }
    LaunchedEffect(Unit) {
        while (true) { delay(30_000); simdi = System.currentTimeMillis() }
    }

    fun git(d: LocalDate) { gun = d }

    val renkSemasi = if (acikTema) lightColorScheme(primary = r.turkuaz, surface = r.kagit)
    else darkColorScheme(primary = r.turkuaz, surface = r.kagit)

    MaterialTheme(colorScheme = renkSemasi) {
        Box(Modifier.fillMaxSize().background(r.zemin)) {
            Desen(r)
            Column(Modifier.fillMaxSize().systemBarsPadding()) {

                // Üst çubuk
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { git(gun.minusDays(1)) }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Önceki gün", tint = r.turkuaz)
                    }
                    IconButton(onClick = { ayarlarAcik = true }) {
                        Icon(Icons.Filled.Settings, "Ayarlar", tint = r.turkuaz)
                    }
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        if (gun == bugun) Text("Bugün", color = r.murekkep, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                        else TextButton(onClick = { git(bugun) }) { Text("Bugün", color = r.turkuaz, fontSize = 17.sp) }
                    }
                    IconButton(onClick = { kibleAcik = true }) {
                        PusulaSimgesi(r.turkuaz)
                    }
                    IconButton(onClick = { tarihSec = true }) {
                        Icon(Icons.Filled.DateRange, "Tarih seç", tint = r.turkuaz)
                    }
                    IconButton(onClick = { git(gun.plusDays(1)) }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Sonraki gün", tint = r.turkuaz)
                    }
                }

                // Hafta şeridi
                key(surum) {
                    HaftaSeridi(gun, bugun, ayarlar.kurulum, kayitlar, r) { git(it) }
                }

                // Yaprak + sıradaki vakit (yana kaydırınca gün değişir)
                var surukle by remember { mutableFloatStateOf(0f) }
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .pointerInput(Unit) {
                            detectHorizontalDragGestures(
                                onDragStart = { surukle = 0f },
                                onDragEnd = {
                                    if (surukle < -120f) git(gun.plusDays(1))
                                    else if (surukle > 120f) git(gun.minusDays(1))
                                },
                                onHorizontalDrag = { _, d -> surukle += d },
                            )
                        }
                ) {
                    Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        AnimatedContent(
                            targetState = gun,
                            transitionSpec = {
                                val y = if (targetState > initialState) 1 else -1
                                (slideInHorizontally { w -> w * y } + fadeIn()) togetherWith
                                    (slideOutHorizontally { w -> -w * y } + fadeOut())
                            },
                            label = "yaprak",
                        ) { g ->
                            Yaprak(g, r, kayitlar, surum, VakitServisi.vakitler(c, g).also { surum }) { i ->
                                kayitlar.degistir(g, i)
                                surum++
                            }
                        }
                        SiradakiKart(r, VakitServisi.siradaki(c, simdi).also { surum }, simdi)
                    }
                }

                // Alt kısım: ilerleme + şehir
                val sayi = remember(gun, surum) { kayitlar.sayi(gun) }
                Column(Modifier.padding(horizontal = 18.dp, vertical = 8.dp)) {
                    Row(Modifier.fillMaxWidth()) {
                        Text(
                            when { sayi == 5 -> "Maşallah, beş vakit tamam!"; sayi > 0 -> "Kılınan namazlar"; else -> "Henüz işaretlenmedi" },
                            color = r.ikincil, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f),
                        )
                        Text("$sayi/5", color = r.ikincil, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { sayi / 5f },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                        color = r.yesil, trackColor = r.ayirac,
                    )
                    // imza
                    Column(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("✦  © ${bugun.year} Hüseyin Kaya  ✦", color = r.altin, fontSize = 13.sp,
                            fontFamily = FontFamily(Font(R.font.montserrat_semibold)))
                        Text("Tüm hakları saklıdır", color = r.ikincil, fontSize = 10.sp, letterSpacing = 0.6.sp)
                    }
                }
            }
            // Kıble bulucu (tam ekran)
            if (kibleAcik) KibleEkrani(r) { kibleAcik = false }
        }

        // Tarih seçici (yıl, ay, gün) — günler yeşil/kırmızı kutulu
        if (tarihSec) {
            TarihSecici(gun, bugun, ayarlar.kurulum, kayitlar, r, kapat = { tarihSec = false }) {
                git(it); tarihSec = false
            }
        }

        // Ayarlar: bildirim + renk modu
        if (ayarlarAcik) {
            AlertDialog(
                onDismissRequest = { ayarlarAcik = false },
                containerColor = r.kagit,
                title = { Text("Ayarlar", color = r.murekkep) },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        // Konum: otomatik bulunur, gerekirse şehir seçilir
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(r.zemin)
                                .clickable { ayarlarAcik = false; sehirAcik = true }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Filled.LocationOn, null, tint = r.turkuaz, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Vakitler için konum", color = r.murekkep, fontSize = 15.sp)
                                Text("Otomatik bulunur, gerekirse değiştir", color = r.ikincil, fontSize = 12.sp)
                            }
                            Text(VakitServisi.konumAdi(c).also { surum }, color = r.turkuaz, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text("  ›", color = r.ikincil, fontSize = 14.sp)
                        }
                        Spacer(Modifier.height(16.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Bildirimler", color = r.murekkep, fontSize = 16.sp)
                                Text(
                                    if (onceler.isEmpty()) "Sadece vakit girdiğinde"
                                    else "Vakitten ${Bildirim.sureListesi(onceler)} önce ve vakit girdiğinde",
                                    color = r.ikincil, fontSize = 12.sp,
                                )
                            }
                            Switch(
                                checked = bildirimAcik,
                                onCheckedChange = {
                                    bildirimAcik = it
                                    ayarlar.bildirim = it
                                    Bildirim.planla(c)
                                    if (it && Build.VERSION.SDK_INT >= 33) izin.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
                                },
                                colors = SwitchDefaults.colors(checkedTrackColor = r.yesil),
                            )
                        }
                        // Vakit bazında bildirim aç/kapa
                        Spacer(Modifier.height(14.dp))
                        Text("Vakit bildirimleri", color = r.ikincil, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text("Bildirim gelmesini istemediğin vakti kapat", color = r.ikincil, fontSize = 12.sp)
                        Spacer(Modifier.height(4.dp))
                        val bugunVakit = remember(surum) { VakitServisi.vakitler(c, LocalDate.now()) }
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(r.zemin).padding(horizontal = 12.dp)) {
                            VAKITLER.forEachIndexed { i, ad ->
                                val acik = i !in kapaliVakitler
                                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(ad, color = if (acik) r.murekkep else r.ikincil, fontSize = 16.sp,
                                        fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                    Text(Gun.saat(bugunVakit[i]), color = if (acik) r.altin else r.ikincil, fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(end = 12.dp))
                                    Switch(
                                        checked = acik && bildirimAcik,
                                        enabled = bildirimAcik,
                                        onCheckedChange = { yeni ->
                                            kapaliVakitler = if (yeni) kapaliVakitler - i else kapaliVakitler + i
                                            ayarlar.kapaliVakitler = kapaliVakitler
                                            Bildirim.planla(c)
                                        },
                                        colors = SwitchDefaults.colors(checkedTrackColor = r.yesil),
                                    )
                                }
                                if (i < 4) HorizontalDivider(color = r.ayirac)
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Sol üstte geri sayım", color = r.murekkep, fontSize = 16.sp)
                                Text("Vakte 60 dk kala saatin yanında kalan dakika", color = r.ikincil, fontSize = 12.sp)
                            }
                            Switch(
                                checked = geriSayimAcik,
                                onCheckedChange = {
                                    geriSayimAcik = it
                                    ayarlar.geriSayim = it
                                    GeriSayim.guncelle(c)
                                    if (it && Build.VERSION.SDK_INT >= 33) izin.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
                                },
                                colors = SwitchDefaults.colors(checkedTrackColor = r.yesil),
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        Text("Ne kadar önce hatırlatılsın? (birden fazla seçebilirsin)", color = r.ikincil, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(6.dp))
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(r.zemin).padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Bildirim.SURELER.forEach { dk ->
                                val secili = dk in onceler
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .height(40.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (secili) r.turkuaz else Color.Transparent)
                                        .clickable {
                                            onceler = if (secili) onceler - dk else (onceler + dk).sorted()
                                            ayarlar.onceler = onceler
                                            Bildirim.planla(c)
                                        },
                                    contentAlignment = Alignment.Center,
                                ) { Text(if (dk == 60) "1 saat" else "$dk dk", color = if (secili) Color.White else r.murekkep, fontWeight = FontWeight.SemiBold, fontSize = 14.sp) }
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        Text("Bildirim sesi", color = r.ikincil, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Bildirim.SESLER.forEach { (anahtar, ad, aciklama) ->
                            val secili = bildirimSesi == anahtar
                            Row(
                                Modifier.fillMaxWidth().clickable {
                                    bildirimSesi = anahtar; ayarlar.ses = anahtar; Bildirim.dinlet(c, anahtar)
                                }.padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(
                                    selected = secili,
                                    onClick = { bildirimSesi = anahtar; ayarlar.ses = anahtar; Bildirim.dinlet(c, anahtar) },
                                    colors = RadioButtonDefaults.colors(selectedColor = r.turkuaz),
                                )
                                Column(Modifier.weight(1f)) {
                                    Text(ad, color = r.murekkep, fontSize = 15.sp)
                                    Text(aciklama, color = r.ikincil, fontSize = 12.sp)
                                }
                                IconButton(onClick = { Bildirim.dinlet(c, anahtar) }) {
                                    Icon(Icons.Filled.PlayArrow, "$ad dinle", tint = r.turkuaz)
                                }
                            }
                        }
                        // Telefondan ses seç
                        val ozelVar = ozelSesAd != null && ayarlar.ozelKanal != null
                        Row(
                            Modifier.fillMaxWidth().clickable {
                                if (ozelVar) { bildirimSesi = "ozel"; ayarlar.ses = "ozel"; Bildirim.dinlet(c, "ozel") }
                                else dosyaSecici.launch(arrayOf("audio/*"))
                            }.padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = bildirimSesi == "ozel",
                                onClick = {
                                    if (ozelVar) { bildirimSesi = "ozel"; ayarlar.ses = "ozel"; Bildirim.dinlet(c, "ozel") }
                                    else dosyaSecici.launch(arrayOf("audio/*"))
                                },
                                colors = RadioButtonDefaults.colors(selectedColor = r.turkuaz),
                            )
                            Column(Modifier.weight(1f)) {
                                Text("Telefondan ses seç", color = r.murekkep, fontSize = 15.sp)
                                Text(ozelSesAd ?: "Telefonundaki bir ses dosyasını seç", color = r.ikincil, fontSize = 12.sp, maxLines = 1)
                            }
                            if (ozelVar) {
                                IconButton(onClick = { Bildirim.dinlet(c, "ozel") }) {
                                    Icon(Icons.Filled.PlayArrow, "Seçilen sesi dinle", tint = r.turkuaz)
                                }
                            }
                            IconButton(onClick = { dosyaSecici.launch(arrayOf("audio/*")) }) {
                                Icon(Icons.Filled.Edit, "Dosya seç", tint = r.turkuaz)
                            }
                        }
                        Text("Seçtiğin ses dosyası sadece telefonunda kalır.", color = r.ikincil, fontSize = 11.sp)
                        Spacer(Modifier.height(14.dp))
                        Text("Renk modu", color = r.ikincil, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(6.dp))
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(r.zemin).padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            listOf(false to "Koyu", true to "Açık").forEach { (deger, ad) ->
                                val secili = acikTema == deger
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .height(40.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (secili) r.kagit else Color.Transparent)
                                        .clickable { acikTema = deger; ayarlar.acikTema = deger },
                                    contentAlignment = Alignment.Center,
                                ) { Text(ad, color = r.murekkep, fontWeight = FontWeight.SemiBold) }
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { ayarlarAcik = false }) { Text("Tamam", color = r.turkuaz) } },
            )
        }

        // Şehir seçimi
        if (sehirAcik) {
            val secili = VakitServisi.sehirAdi(c)
            fun sec(ad: String?) {
                VakitServisi.sehirSec(c, ad)
                sehirAcik = false
                kapsam.launch {
                    if (ad == null) {
                        if (!VakitServisi.konumGuncelle(c)) izin.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION))
                    }
                    surum++
                    yukle()
                }
            }
            AlertDialog(
                onDismissRequest = { sehirAcik = false },
                containerColor = r.kagit,
                title = { Text("Şehir Seç", color = r.murekkep) },
                text = {
                    LazyColumn(Modifier.heightIn(max = 440.dp)) {
                        item {
                            SehirSatiri("Konumumu kullan", secili == null, r, ikon = true) { sec(null) }
                            Text(
                                "Vakitler internet varsa Diyanet yöntemiyle indirilir, yoksa telefonda hesaplanır.",
                                color = r.ikincil, fontSize = 12.sp, modifier = Modifier.padding(vertical = 6.dp),
                            )
                            HorizontalDivider(color = r.ayirac)
                        }
                        items(VakitServisi.sehirler) { s -> SehirSatiri(s.ad, secili == s.ad, r) { sec(s.ad) } }
                    }
                },
                confirmButton = { TextButton(onClick = { sehirAcik = false }) { Text("Kapat", color = r.turkuaz) } },
            )
        }
    }
}

// ---------- Parçalar ----------

@Composable
fun Desen(r: Renk) {
    Canvas(Modifier.fillMaxSize()) {
        val adim = 64.dp.toPx()
        val k = 14.dp.toPx()
        val kosegen = k * 1.4142f
        val renk = r.altin.copy(alpha = 0.16f)
        val cizgi = Stroke(width = 1.dp.toPx())
        var y = 0f
        while (y < size.height + adim) {
            var x = 0f
            while (x < size.width + adim) {
                val m = Offset(x + adim / 2, y + adim / 2)
                drawRect(renk, topLeft = Offset(m.x - k, m.y - k), size = androidx.compose.ui.geometry.Size(2 * k, 2 * k), style = cizgi)
                val p = Path().apply {
                    moveTo(m.x, m.y - kosegen); lineTo(m.x + kosegen, m.y)
                    lineTo(m.x, m.y + kosegen); lineTo(m.x - kosegen, m.y); close()
                }
                drawPath(p, renk, style = cizgi)
                drawCircle(renk, radius = 6.dp.toPx(), center = m, style = cizgi)
                x += adim
            }
            y += adim
        }
        drawRect(
            Brush.radialGradient(
                listOf(Color.Transparent, r.zemin.copy(alpha = 0.6f)),
                center = center, radius = max(size.width, size.height) * 0.75f,
            )
        )
    }
}

@Composable
fun HaftaSeridi(secili: LocalDate, bugun: LocalDate, kurulum: LocalDate, kayitlar: Kayitlar, r: Renk, sec: (LocalDate) -> Unit) {
    val bas = Gun.haftaBasi(secili)
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (i in 0L..6L) {
            val g = bas.plusDays(i)
            val sayi = kayitlar.sayi(g)
            val tam = sayi == 5
            // geçmişte bir vakit bile eksikse kırmızı (uygulamanın kurulduğu günden itibaren)
            val kacirildi = g < bugun && !g.isBefore(kurulum) && sayi < 5
            val dolu = tam || kacirildi
            val zemin = when { tam -> r.yesil; kacirildi -> r.kirmizi; else -> r.kagit }
            Column(
                Modifier
                    .weight(1f)
                    .height(58.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(zemin)
                    .border(2.dp, if (g == secili) r.turkuaz else Color.Transparent, RoundedCornerShape(12.dp))
                    .clickable { sec(g) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(Gun.kisaGun(g), fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                    color = if (dolu) Color.White.copy(alpha = 0.85f) else r.ikincil)
                Text("${g.dayOfMonth}", fontSize = 17.sp, fontWeight = FontWeight.Bold,
                    color = when { dolu -> Color.White; g == bugun -> r.turkuaz; else -> r.murekkep })
                Box(Modifier.size(5.dp).clip(CircleShape)
                    .background(if (sayi > 0 && !dolu) r.ikincil.copy(alpha = 0.6f) else Color.Transparent))
            }
        }
    }
}

@Composable
fun Yaprak(g: LocalDate, r: Renk, kayitlar: Kayitlar, surum: Int, vakitler: List<Long>, tikle: (Int) -> Unit) {
    val sekil = RoundedCornerShape(18.dp)
    Column(Modifier.fillMaxWidth().shadow(10.dp, sekil).clip(sekil).background(r.kagit)) {
        Box(
            Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(r.turkuaz, r.turkuazKoyu))).padding(vertical = 11.dp),
            contentAlignment = Alignment.Center,
        ) { Text(Gun.ayYil(g), color = r.bantYazi, fontWeight = FontWeight.Bold, fontSize = 15.sp) }

        Row(
            Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("${g.dayOfMonth}", fontSize = 44.sp, fontWeight = FontWeight.ExtraBold, color = r.murekkep)
            Spacer(Modifier.width(10.dp))
            Text(Gun.gunAdi(g), fontSize = 22.sp, fontWeight = FontWeight.Bold, color = r.murekkep)
        }

        val soz = Soz.gunun(g)
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(12.dp)).background(r.ayetZemin).padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(if (soz.ayet) "Günün Ayeti" else "Günün Hadisi", color = r.ayetEtiket, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(3.dp))
            Text(soz.metin, color = r.murekkep, fontSize = 15.sp, fontFamily = FontFamily.Serif, textAlign = TextAlign.Center, lineHeight = 21.sp)
            Spacer(Modifier.height(4.dp))
            Text(soz.kaynak, color = r.ikincil, fontSize = 12.sp)
        }

        Canvas(Modifier.fillMaxWidth().padding(horizontal = 14.dp).height(2.dp)) {
            drawLine(r.ayirac, Offset(0f, size.height / 2), Offset(size.width, size.height / 2),
                strokeWidth = 3f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f)))
        }

        val titresim = LocalHapticFeedback.current
        Column(Modifier.padding(vertical = 4.dp)) {
            VAKITLER.forEachIndexed { i, ad ->
                val kilindi = remember(g, surum) { kayitlar.kilindi(g, i) }
                Row(
                    Modifier.fillMaxWidth().clickable {
                        titresim.performHapticFeedback(HapticFeedbackType.LongPress)
                        tikle(i)
                    }.padding(horizontal = 16.dp).heightIn(min = 50.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // açık modda vakit isimleri hep koyu, koyu modda kılınan vakit yeşil
                    val yaziRengi = when { r.acik -> Color(0xFF1C150E); kilindi -> r.yesil; else -> r.murekkep }
                    Text(ad, color = yaziRengi, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    // saatler kutunun hemen solunda, alt alta hizalı
                    Text(Gun.saat(vakitler[i]), color = r.altin, fontSize = 18.sp, fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.End, maxLines = 1, modifier = Modifier.width(74.dp).padding(end = 12.dp))
                    Box(
                        Modifier.size(28.dp).clip(RoundedCornerShape(8.dp))
                            .background(if (kilindi) r.yesil else Color.Transparent)
                            .border(BorderStroke(2.dp, if (kilindi) r.yesil else r.ikincil), RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (kilindi) Icon(Icons.Filled.Check, "Kılındı", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
                if (i < 4) HorizontalDivider(Modifier.padding(start = 16.dp), color = r.ayirac)
            }
        }
    }
}

@Composable
fun SiradakiKart(r: Renk, s: VakitServisi.Siradaki, simdi: Long) {
    val sekil = RoundedCornerShape(16.dp)
    Row(
        Modifier.fillMaxWidth().clip(sekil).background(r.kagit.copy(alpha = 0.94f))
            .border(1.dp, r.altin.copy(alpha = 0.35f), sekil).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(r.ayetZemin),
            contentAlignment = Alignment.Center,
        ) { Text(if (s.indeks == 0 || s.indeks >= 3) "☾" else "☀", color = r.altin, fontSize = 22.sp) }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(if (s.yarin) "Sıradaki vakit (yarın)" else "Sıradaki vakit", color = r.ikincil, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Text(VAKITLER[s.indeks], color = r.murekkep, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        Text("${Gun.kalan(s.saat, simdi)} kaldı", color = r.altin, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
    }
}

@Composable
fun SehirSatiri(ad: String, secili: Boolean, r: Renk, ikon: Boolean = false, tikla: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = tikla).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (ikon) {
            Icon(Icons.Filled.LocationOn, null, tint = r.turkuaz, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(ad, color = r.murekkep, fontSize = 16.sp, modifier = Modifier.weight(1f))
        if (secili) Icon(Icons.Filled.Check, "Seçili", tint = r.turkuaz)
    }
}

@Composable
fun TarihSecici(
    baslangic: LocalDate, bugun: LocalDate, kurulum: LocalDate, kayitlar: Kayitlar, r: Renk,
    kapat: () -> Unit, sec: (LocalDate) -> Unit,
) {
    var yil by remember { mutableIntStateOf(baslangic.year) }
    var ay by remember { mutableIntStateOf(baslangic.monthValue) }
    var gun by remember { mutableIntStateOf(baslangic.dayOfMonth) }
    val aylar = listOf("Oca", "Şub", "Mar", "Nis", "May", "Haz", "Tem", "Ağu", "Eyl", "Eki", "Kas", "Ara")
    val ilk = LocalDate.of(yil, ay, 1)
    val gunSayisi = ilk.lengthOfMonth()
    val bosluk = ilk.dayOfWeek.value - 1 // Pazartesi = 0

    AlertDialog(
        onDismissRequest = kapat,
        containerColor = r.kagit,
        title = { Text("Tarih Seç", color = r.murekkep) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Etiket("Yıl", r)
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(r.zemin),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { yil-- }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Önceki yıl", tint = r.turkuaz) }
                    Text("$yil", color = r.murekkep, fontSize = 22.sp, fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                    IconButton(onClick = { yil++ }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Sonraki yıl", tint = r.turkuaz) }
                }

                Etiket("Ay", r)
                for (satir in 0..2) {
                    Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (s in 0..3) {
                            val m = satir * 4 + s + 1
                            Box(
                                Modifier.weight(1f).height(38.dp).clip(RoundedCornerShape(10.dp))
                                    .background(if (m == ay) r.turkuaz else r.zemin)
                                    .clickable { ay = m },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(aylar[m - 1], color = if (m == ay) Color.White else r.murekkep,
                                    fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                Etiket("Gün", r)
                Row(Modifier.fillMaxWidth()) {
                    listOf("Pzt", "Sal", "Çar", "Per", "Cum", "Cmt", "Paz").forEach {
                        Text(it, color = r.ikincil, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                    }
                }
                Spacer(Modifier.height(4.dp))
                val satirSayisi = (bosluk + gunSayisi + 6) / 7
                for (satir in 0 until satirSayisi) {
                    Row(Modifier.fillMaxWidth()) {
                        for (sutun in 0..6) {
                            val g = satir * 7 + sutun - bosluk + 1
                            if (g in 1..gunSayisi) {
                                val d = LocalDate.of(yil, ay, g)
                                val sayi = kayitlar.sayi(d)
                                val tam = sayi == 5
                                val eksik = !tam && d < bugun && !d.isBefore(kurulum)
                                val seciliMi = g == gun
                                Box(
                                    Modifier.weight(1f).padding(2.dp).height(36.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(when { tam -> r.yesil; eksik -> r.kirmizi; else -> Color.Transparent })
                                        .border(2.dp, if (seciliMi) r.turkuaz else Color.Transparent, RoundedCornerShape(9.dp))
                                        .clickable { gun = g; sec(d) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text("$g",
                                        color = when { tam || eksik -> Color.White; d == bugun -> r.turkuaz; else -> r.murekkep },
                                        fontSize = 15.sp,
                                        fontWeight = if (tam || eksik || seciliMi || d == bugun) FontWeight.Bold else FontWeight.Normal)
                                }
                            } else {
                                Spacer(Modifier.weight(1f).height(40.dp))
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.Center) {
                    listOf(r.yesil to "Beş vakit tamam", r.kirmizi to "Eksik vakit").forEach { (renk, yazi) ->
                        Box(Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).background(renk).align(Alignment.CenterVertically))
                        Text(" $yazi   ", color = r.ikincil, fontSize = 12.sp)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { sec(LocalDate.of(yil, ay, minOf(gun, gunSayisi))) }) { Text("Git", color = r.turkuaz) }
        },
        dismissButton = { TextButton(onClick = kapat) { Text("Vazgeç", color = r.turkuaz) } },
    )
}

@Composable
private fun Etiket(s: String, r: Renk) {
    Text(s, color = r.ikincil, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 10.dp, bottom = 6.dp))
}
