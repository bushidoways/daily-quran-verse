package id.my.ananglesmana.daily

import android.app.PendingIntent
import android.app.WallpaperManager
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.res.ColorStateList
import android.net.ConnectivityManager
import android.os.Handler
import android.os.Looper
import android.os.PersistableBundle
import android.text.SpannableStringBuilder
import android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
import android.text.style.ForegroundColorSpan
import android.text.style.TypefaceSpan
import android.util.Log
import android.util.SizeF
import android.util.TypedValue.COMPLEX_UNIT_DIP
import android.util.TypedValue.COMPLEX_UNIT_SP
import android.view.View
import android.widget.RemoteViews
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.util.Locale
import kotlin.concurrent.thread
import kotlin.random.Random

private const val ANOTHER = "id.my.ananglesmana.daily.ANOTHER"
private const val COPY = "id.my.ananglesmana.daily.COPY"
internal const val LANGUAGE = "id.my.ananglesmana.daily.LANGUAGE"

/**
 * Tiap baris satu bagian yang tampil utuh, "surah awal akhir". Ayat disambung kalau mushaf Kemenag
 * menandai ujungnya dengan waqaf lā (jangan berhenti), supaya maknanya tidak kepotong seperti 107:4.
 */
private fun passages(context: Context): List<String> =
    context.resources.openRawResource(R.raw.passages).bufferedReader().use { it.readLines() }

/** Urutan acak per pengguna per tahun, jadi tidak ada bagian yang berulang dalam setahun. */
internal fun dailyPassage(passages: List<String>, seed: Int, date: LocalDate): String =
    passages.shuffled(Random(seed xor (date.year * 7919)))[date.dayOfYear - 1]

internal fun randomPassage(context: Context): String =
    (passages(context) - prefs(context).getString("passage", "")!!).random()

private val WIDGETS = listOf(SmallWidget::class, MediumWidget::class, VerseWidget::class)

internal fun prefs(context: Context): SharedPreferences =
    context.getSharedPreferences("verse", Context.MODE_PRIVATE)

internal fun shownToday(context: Context) = prefs(context).getLong("day", -1) == LocalDate.now().toEpochDay()

/** Sebelum dipilih, terjemahan mengikuti bahasa HP. */
internal fun indonesian(context: Context) =
    prefs(context).getBoolean("indonesian", Locale.getDefault().language in listOf("id", "in"))

private fun credit(indonesian: Boolean) =
    if (indonesian) "Terjemahan Kemenag, EQuran.id" else "Sahih International"

/** Ukuran large. Namanya dipertahankan supaya widget yang sudah terpasang tidak hilang. */
open class VerseWidget : AppWidgetProvider() {

    private companion object {
        val clearCopied = Handler(Looper.getMainLooper())
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = refresh(context)

    override fun onReceive(context: Context, intent: Intent) {
        watchLock(context)
        when (intent.action) {
            ANOTHER -> load(context, randomPassage(context))
            COPY -> copy(context.applicationContext)
            LANGUAGE -> refresh(context)
            else -> super.onReceive(context, intent)
        }
    }

    /** Mengambil ulang kalau harinya sudah ganti, atau ayat yang tersimpan bukan dalam bahasa pilihan. */
    private fun refresh(context: Context) {
        val prefs = prefs(context)
        val today = shownToday(context)
        if (today && prefs.getString("credit", null) == credit(indonesian(context))) return render(context)
        val passage = if (today) prefs.getString("passage", null) else null
        load(context, passage)
        // Widget yang baru dipasang masih di standby bucket NEVER, jadi job-nya ditahan sistem.
        // Ambil juga langsung dari sini, selagi LockService menjaga prosesnya tetap hidup.
        // Job tetap jadi cadangan kalau jaringan belum ada.
        thread { update(context.applicationContext, passage) }
    }

    /** Layanannya hidup selama masih ada widget yang terpasang. */
    private fun watchLock(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val service = Intent(context, LockService::class.java)
        if (WIDGETS.any { manager.getAppWidgetIds(ComponentName(context, it.java)).isNotEmpty() }) {
            // Sistem menolak kalau dipanggil dari latar belakang; tap tombol atau restart berikutnya mencoba lagi
            runCatching { context.startForegroundService(service) }
        } else context.stopService(service)
    }

    /** Tanda "Copied" tampil di widget, karena Android 12 belum punya konfirmasi salin bawaan. */
    private fun copy(context: Context) {
        val prefs = prefs(context)
        val text = "${prefs.getString("arabic", "")}\n\n${prefs.getString("translation", "")}\n\n" +
            "${prefs.getString("surah", "")} ${prefs.getString("ref", "")} (${prefs.getString("credit", "")})"
        context.getSystemService(ClipboardManager::class.java)
            .setPrimaryClip(ClipData.newPlainText(context.getString(R.string.app_name), text))
        render(context, R.string.copied)
        clearCopied.postDelayed({ render(context) }, 2_000)
    }

    /** [passage] null berarti ayat harian; tanggalnya dihitung saat job benar-benar jalan. */
    private fun load(context: Context, passage: String?) {
        clearCopied.removeCallbacksAndMessages(null)
        val prefs = prefs(context)
        if ("seed" !in prefs) prefs.edit().putInt("seed", Random.nextInt()).apply()
        val online = context.getSystemService(ConnectivityManager::class.java).activeNetwork != null
        render(context, if (online) R.string.loading else R.string.retrying)
        context.getSystemService(JobScheduler::class.java).schedule(
            JobInfo.Builder(1, ComponentName(context, VerseJob::class.java))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setExpedited(true)
                .setExtras(PersistableBundle().apply { putString("passage", passage) })
                .build()
        )
    }
}

class SmallWidget : VerseWidget()

class MediumWidget : VerseWidget()

class VerseJob : JobService() {

    override fun onStartJob(params: JobParameters): Boolean {
        thread {
            val updated = update(this, params.extras.getString("passage"))
            jobFinished(params, !updated)
        }
        return true
    }

    override fun onStopJob(params: JobParameters) = true
}

private fun update(context: Context, passage: String?): Boolean {
    val result = runCatching { fetch(context, passage) }
        .onFailure { Log.w("VerseWidget", "Gagal memuat ayat", it) }
    render(context, if (result.isSuccess) null else R.string.retrying)
    return result.isSuccess
}

/** Bergantian, supaya permintaan lama tidak menimpa hasil dalam bahasa yang baru dipilih. */
@Synchronized
internal fun fetch(context: Context, requested: String?) {
    val prefs = prefs(context)
    val today = LocalDate.now()
    val passage = requested ?: dailyPassage(passages(context), prefs.getInt("seed", 0), today)
    val (surah, first, last) = passage.split(" ").map(String::toInt)
    val indonesian = indonesian(context)

    val editions = if (indonesian) "quran-uthmani" else "quran-uthmani,en.sahih"
    val quran = get(
        "https://api.alquran.cloud/v1/surah/$surah/editions/$editions?offset=${first - 1}&limit=${last - first + 1}"
    ).getJSONArray("data")
    val arabic = quran.getJSONObject(0).getJSONArray("ayahs").verses("numberInSurah", "text", first..last)
    val name: String
    val translation: List<String>
    if (indonesian) {
        val kemenag = get("https://equran.id/api/v2/surat/$surah").getJSONObject("data")
        name = kemenag.getString("namaLatin")
        translation = kemenag.getJSONArray("ayat").verses("nomorAyat", "teksIndonesia", first..last)
    } else {
        name = quran.getJSONObject(1).getString("englishName")
        translation = quran.getJSONObject(1).getJSONArray("ayahs").verses("numberInSurah", "text", first..last)
    }

    prefs.edit()
        .putLong("day", today.toEpochDay())
        .putString("passage", passage)
        .putString("surah", name)
        .putString("ref", if (first == last) "$surah:$first" else "$surah:$first-$last")
        .putString("arabic", arabicText(arabic, first))
        .putString("translation", translation.joinToString(" "))
        .putString("credit", credit(indonesian))
        .apply()
}

private fun get(url: String): JSONObject {
    val connection = URL(url).openConnection() as HttpURLConnection
    connection.connectTimeout = 5_000
    connection.readTimeout = 5_000
    return try {
        JSONObject(connection.inputStream.bufferedReader().readText())
    } finally {
        connection.disconnect()
    }
}

/** Dicari lewat nomor ayatnya. Satu saja hilang, semuanya batal dan ayat lama dipertahankan. */
private fun JSONArray.verses(number: String, text: String, range: IntRange): List<String> {
    val verses = (0 until length()).map(::getJSONObject).associate { it.getInt(number) to it.getString(text).trim() }
    return range.map(verses::getValue)
}

/** Nomor ayat hanya perlu kalau ada lebih dari satu ayat. */
internal fun arabicText(verses: List<String>, first: Int): String =
    verses.singleOrNull() ?: verses.withIndex().joinToString(" ") { (i, verse) ->
        "$verse ﴿${"${first + i}".map { '٠' + (it - '0') }.joinToString("")}﴾"
    }

/**
 * Warna kaca dari warna utama wallpaper: ronanya tetap, terangnya diturunkan.
 * Widget tidak bisa memakai blur, jadi kepekatannya dijaga supaya teks putih tetap 4.5:1 di wallpaper putih polos.
 */
internal fun glassTint(wallpaper: Int): Int {
    val channels = listOf(16, 8, 0).map { wallpaper shr it and 0xFF }
    val brightest = channels.max().coerceAtLeast(1)
    return channels.fold(0xB8) { color, channel -> (color shl 8) or (channel * 34 / brightest + 8) }
}

/** Selalu menggambar ayat terakhir yang tersimpan, termasuk saat offline. */
internal fun render(context: Context, status: Int? = null) {
    val note = status?.let(context::getString)
    val shortNote = if (status == R.string.retrying) context.getString(R.string.retrying_short) else note
    val prefs = prefs(context)
    val ref = prefs.getString("ref", null)
    // Launcher memilih tampilan terbesar yang muat, jadi ketiganya ikut berubah saat widget di-resize
    val views = RemoteViews(
        mapOf(
            SizeF(110f, 110f) to layout(context, 20f, 13f, "\n", shortNote ?: ref).apply {
                // Dua tombol 36dp supaya nama surah tetap kebagian tempat
                for (button in listOf(R.id.copy, R.id.another)) setViewLayoutWidth(button, 36f, COMPLEX_UNIT_DIP)
            },
            SizeF(230f, 110f) to layout(context, 25f, 15f, "  ", joined(ref, note)),
            SizeF(230f, 260f) to layout(context, 30f, 17f, "  ", joined(ref, note)),
        )
    )
    for (widget in WIDGETS) {
        AppWidgetManager.getInstance(context).updateAppWidget(ComponentName(context, widget.java), views)
    }
}

private fun joined(vararg parts: String?) = parts.filterNotNull().joinToString(" · ")

private fun layout(context: Context, arabicSp: Float, translationSp: Float, gap: String, detail: String?): RemoteViews {
    val prefs = prefs(context)
    val views = RemoteViews(context.packageName, R.layout.widget)
    val items = RemoteViews.RemoteCollectionItems.Builder()

    WallpaperManager.getInstance(context).getWallpaperColors(WallpaperManager.FLAG_SYSTEM)?.let {
        val tint = ColorStateList.valueOf(glassTint(it.primaryColor.toArgb()))
        views.setColorStateList(android.R.id.background, "setBackgroundTintList", tint)
    }
    val source = SpannableStringBuilder()
    prefs.getString("surah", null)?.let {
        source.append(it, TypefaceSpan("sans-serif-medium"), SPAN_EXCLUSIVE_EXCLUSIVE)
        source.setSpan(ForegroundColorSpan(context.getColor(R.color.ink)), 0, source.length, SPAN_EXCLUSIVE_EXCLUSIVE)
        source.append(gap)
    }
    views.setTextViewText(R.id.source, source.append(detail.orEmpty()))
    if ("passage" in prefs) {
        views.setViewVisibility(R.id.copy, View.VISIBLE)
        // ListView supaya ayat panjang bisa di-scroll; id ikut bagiannya agar ayat baru mulai dari atas
        items.addItem(
            prefs.getString("passage", null).hashCode().toLong(),
            RemoteViews(context.packageName, R.layout.verse).apply {
                setTextViewText(R.id.arabic, prefs.getString("arabic", ""))
                setTextViewText(R.id.translation, prefs.getString("translation", ""))
                setTextViewTextSize(R.id.arabic, COMPLEX_UNIT_SP, arabicSp)
                setTextViewTextSize(R.id.translation, COMPLEX_UNIT_SP, translationSp)
            }
        )
    }
    views.setRemoteAdapter(R.id.verse, items.setHasStableIds(true).build())
    views.setEmptyView(R.id.verse, R.id.empty)
    for ((button, action) in listOf(R.id.another to ANOTHER, R.id.copy to COPY)) {
        val intent = Intent(context, VerseWidget::class.java).setAction(action)
        views.setOnClickPendingIntent(button, PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_IMMUTABLE))
    }
    return views
}
