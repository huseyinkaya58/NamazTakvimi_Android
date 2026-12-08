package com.namaztakvimi.app

import android.content.Context
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.ceil
import kotlin.math.max

val VAKITLER = listOf("Sabah", "Öğle", "İkindi", "Akşam", "Yatsı")

/** Tarih yardımcıları (Türkçe, hafta Pazartesi başlar) */
object Gun {
    private val aylar = listOf("Ocak", "Şubat", "Mart", "Nisan", "Mayıs", "Haziran",
        "Temmuz", "Ağustos", "Eylül", "Ekim", "Kasım", "Aralık")
    private val gunler = listOf("Pazartesi", "Salı", "Çarşamba", "Perşembe", "Cuma", "Cumartesi", "Pazar")
    private val kisa = listOf("Pzt", "Sal", "Çar", "Per", "Cum", "Cmt", "Paz")

    fun anahtar(d: LocalDate): String = d.toString() // 2026-11-26
    fun ayYil(d: LocalDate) = "${aylar[d.monthValue - 1]} ${d.year}"
    fun gunAdi(d: LocalDate) = gunler[d.dayOfWeek.value - 1]
    fun kisaGun(d: LocalDate) = kisa[d.dayOfWeek.value - 1]
    fun haftaBasi(d: LocalDate): LocalDate = d.minusDays((d.dayOfWeek.value - DayOfWeek.MONDAY.value).toLong())

    fun saat(ms: Long): String {
        val t = java.time.Instant.ofEpochMilli(ms).atZone(java.time.ZoneId.systemDefault())
        return "%02d:%02d".format(t.hour, t.minute)
    }

    fun kalan(hedef: Long, simdi: Long): String {
        val dk = max(0, ceil((hedef - simdi) / 60000.0).toInt())
        return if (dk >= 60) "${dk / 60} sa ${dk % 60} dk" else "$dk dk"
    }
}

/** Kılınan vakitler: her gün için 5 bitlik maske (telefonda saklanır) */
class Kayitlar(context: Context) {
    private val prefs = context.getSharedPreferences("kayitlar", Context.MODE_PRIVATE)

    fun maske(d: LocalDate): Int = prefs.getInt(Gun.anahtar(d), 0)
    fun kilindi(d: LocalDate, i: Int) = maske(d) and (1 shl i) != 0
    fun sayi(d: LocalDate) = Integer.bitCount(maske(d) and 0b11111)
    fun degistir(d: LocalDate, i: Int) {
        prefs.edit().putInt(Gun.anahtar(d), maske(d) xor (1 shl i)).apply()
    }
}

/** Ayarlar */
class Ayarlar(context: Context) {
    private val prefs = context.getSharedPreferences("ayarlar", Context.MODE_PRIVATE)

    var bildirim: Boolean
        get() = prefs.getBoolean("bildirim", true)
        set(v) = prefs.edit().putBoolean("bildirim", v).apply()

    /** Bildirim sesi: varsayilan ya da Bildirim.SESLER içindeki ney sesleri */
    var ses: String
        get() = (prefs.getString("ses", "tini") ?: "tini").let { s ->
            when {
                s == "ozel" && ozelKanal != null -> s
                Bildirim.SESLER.any { it.first == s } -> s
                else -> "tini"
            }
        }
        set(v) = prefs.edit().putString("ses", v).apply()

    /** Telefondan seçilen özel ses */
    var ozelUri: String?
        get() = prefs.getString("ozelUri", null)
        set(v) = prefs.edit().putString("ozelUri", v).apply()
    var ozelAd: String?
        get() = prefs.getString("ozelAd", null)
        set(v) = prefs.edit().putString("ozelAd", v).apply()
    var ozelKanal: String?
        get() = prefs.getString("ozelKanal", null)
        set(v) = prefs.edit().putString("ozelKanal", v).apply()

    /** Vakitten kaç dakika önce hatırlatılsın (çoklu): 15, 30, 45, 60. Boş = sadece vakit girince */
    var onceler: List<Int>
        get() {
            val s = prefs.getString("onceler", null)
                ?: return listOf(prefs.getInt("once", 15).let { if (it in listOf(15, 30, 45, 60)) it else 15 })
            return s.split(",").mapNotNull { it.toIntOrNull() }.filter { it in listOf(15, 30, 45, 60) }.sorted()
        }
        set(v) = prefs.edit().putString("onceler", v.sorted().joinToString(",")).apply()

    /** Uygulamanın ilk açıldığı gün (kırmızı renklendirme bu günden başlar) */
    val kurulum: LocalDate
        get() {
            prefs.getString("kurulum", null)?.let { return LocalDate.parse(it) }
            val bugun = LocalDate.now()
            prefs.edit().putString("kurulum", bugun.toString()).apply()
            return bugun
        }

    /** Bildirimi kapatılan vakitler (0=Sabah … 4=Yatsı) */
    var kapaliVakitler: Set<Int>
        get() = (prefs.getString("kapaliVakitler", "") ?: "").split(",").mapNotNull { it.toIntOrNull() }.filter { it in 0..4 }.toSet()
        set(v) = prefs.edit().putString("kapaliVakitler", v.sorted().joinToString(",")).apply()

    /** Sol üstte (durum çubuğunda) vakte 60 dk kala geri sayım simgesi */
    var geriSayim: Boolean
        get() = prefs.getBoolean("geriSayim", true)
        set(v) = prefs.edit().putBoolean("geriSayim", v).apply()

    var acikTema: Boolean
        get() = prefs.getBoolean("acikTema", false)
        set(v) = prefs.edit().putBoolean("acikTema", v).apply()
}

/** Günün ayeti / hadisi (kısa, sade mealler) */
data class Soz(val ayet: Boolean, val metin: String, val kaynak: String) {
    companion object {
        fun gunun(d: LocalDate): Soz {
            val n = ChronoUnit.DAYS.between(LocalDate.of(2000, 1, 1), d).toInt()
            return liste[((n % liste.size) + liste.size) % liste.size]
        }

        val liste = listOf(
            Soz(true, "Şüphesiz zorlukla beraber bir kolaylık vardır.", "İnşirah Suresi, 6"),
            Soz(false, "Ameller ancak niyetlere göredir.", "Buhârî, Bed'ü'l-vahy 1"),
            Soz(true, "Kalpler ancak Allah'ı anmakla huzur bulur.", "Ra'd Suresi, 28"),
            Soz(false, "Kapınızın önünde bir nehir olsa ve her gün beş kez yıkansanız üzerinizde kir kalır mı? Beş vakit namaz da böyledir; Allah onlarla hataları siler.", "Buhârî, Mevâkît 6"),
            Soz(true, "Allah hiç kimseye gücünün yetmeyeceği bir yük yüklemez.", "Bakara Suresi, 286"),
            Soz(false, "Kolaylaştırın, zorlaştırmayın; müjdeleyin, nefret ettirmeyin.", "Buhârî, İlim 11"),
            Soz(true, "Siz beni anın, ben de sizi anayım. Bana şükredin, nankörlük etmeyin.", "Bakara Suresi, 152"),
            Soz(false, "Allah katında amellerin en sevimlisi, az da olsa devamlı olanıdır.", "Buhârî, Rikak 18"),
            Soz(true, "Ey iman edenler! Sabır ve namazla yardım dileyin. Şüphesiz Allah sabredenlerle beraberdir.", "Bakara Suresi, 153"),
            Soz(false, "Sizden biriniz kendisi için istediğini kardeşi için de istemedikçe gerçek anlamda iman etmiş olmaz.", "Buhârî, Îmân 7"),
            Soz(true, "Namaz, müminlere belirli vakitlerde farz kılınmıştır.", "Nisâ Suresi, 103"),
            Soz(false, "Müslüman, elinden ve dilinden Müslümanların emin olduğu kimsedir.", "Buhârî, Îmân 4"),
            Soz(true, "Rabbiniz şöyle buyurdu: Bana dua edin, size karşılık vereyim.", "Mü'min Suresi, 60"),
            Soz(false, "Temizlik imanın yarısıdır.", "Müslim, Tahâret 1"),
            Soz(true, "Namazlara ve orta namaza devam edin.", "Bakara Suresi, 238"),
            Soz(false, "Kardeşinin yüzüne gülümsemen senin için bir sadakadır.", "Tirmizî, Birr 36"),
            Soz(true, "Şüphesiz namaz, hayasızlıktan ve kötülükten alıkoyar.", "Ankebût Suresi, 45"),
            Soz(false, "Allah'a ve ahiret gününe iman eden, ya hayır söylesin ya da sussun.", "Buhârî, Edeb 31"),
            Soz(true, "Kullarım sana beni sorduklarında bilsinler ki ben onlara çok yakınım.", "Bakara Suresi, 186"),
            Soz(false, "Güçlü kimse güreşte rakibini yenen değil, öfkelendiğinde kendine hâkim olandır.", "Buhârî, Edeb 76"),
            Soz(true, "Allah'ın rahmetinden ümidinizi kesmeyin. Şüphesiz Allah bütün günahları bağışlar.", "Zümer Suresi, 53"),
            Soz(false, "Allah sizin dış görünüşünüze ve mallarınıza bakmaz; kalplerinize ve amellerinize bakar.", "Müslim, Birr 34"),
            Soz(true, "Kim Allah'a tevekkül ederse, Allah ona yeter.", "Talâk Suresi, 3"),
            Soz(false, "İnsanların çoğunun kıymetini bilmediği iki nimet vardır: sağlık ve boş vakit.", "Buhârî, Rikak 1"),
            Soz(true, "Şükrederseniz, elbette size nimetimi artırırım.", "İbrâhim Suresi, 7"),
            Soz(false, "Kulun Rabbine en yakın olduğu an secde hâlidir; öyleyse secdede duayı çoğaltın.", "Müslim, Salât 215"),
            Soz(true, "Kim zerre ağırlığınca bir iyilik yaparsa onun karşılığını görür.", "Zilzâl Suresi, 7"),
            Soz(false, "Merhamet etmeyene merhamet edilmez.", "Buhârî, Edeb 18"),
            Soz(true, "İyilikle kötülük bir olmaz. Sen kötülüğü en güzel şekilde karşıla.", "Fussilet Suresi, 34"),
            Soz(false, "Sabah namazını kılan kimse Allah'ın koruması altındadır.", "Müslim, Mesâcid 261"),
            Soz(true, "Rabbimiz! Bize dünyada da iyilik ver, ahirette de iyilik ver ve bizi ateş azabından koru.", "Bakara Suresi, 201"),
            Soz(false, "Sizin en hayırlınız Kur'an'ı öğrenen ve öğretendir.", "Buhârî, Fezâilü'l-Kur'ân 21"),
            Soz(true, "İnsan için ancak çalıştığının karşılığı vardır.", "Necm Suresi, 39"),
            Soz(false, "Kim bir hayra vesile olursa, onu yapan kadar sevap alır.", "Müslim, İmâre 133"),
        )
    }
}
