# Rencana kerja widget 0.8.0

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task.

**Goal:** Ayat yang bersambung tampil utuh, dengan pilihan terjemahan Indonesia atau English.

**Architecture:** Daftar 5.213 bagian dibuat sekali dan ikut di APK. Widget memilih satu baris, mengambil teksnya dari API, lalu menyimpan hasil jadinya di SharedPreferences seperti sekarang. Bahasa dipilih di activity yang selama ini tidak terlihat.

**Tech Stack:** Kotlin, RemoteViews, tanpa dependency tambahan.

**Spec:** `docs/superpowers/specs/2026-12-26-widget-ayat-utuh-design.md`

## Global Constraints

- minSdk 31, targetSdk 37, versionCode 9, versionName `0.8.0`.
- Tap di teks ayat tidak melakukan apa-apa. Tombol tetap dua.
- Gagal mengambil data: ayat lama dipertahankan.
- Tidak di-commit sebelum Nang meminta.

## Review Focus

- Salah satu dari dua layanan mati: ayat lama tetap tampil, tidak pernah Arab dan terjemahan dari ayat berbeda (Task 2).
- Bahasa diganti saat pengambilan sebelumnya masih jalan: hasil akhirnya bahasa yang dipilih (Task 3).
- Widget kedua ditaruh di hari baru: tetap mulai dari ayat harian (Task 3).
- Update dari 0.7.0 dengan data lama: langsung terisi, tidak kosong (Task 3).
- Bagian terpanjang di ukuran small: bisa di-scroll sampai habis (Task 2).

## Task 1: Daftar bagian

**Files:** buat `android/src/main/res/raw/passages.txt`, ganti `DailyVerseTest.kt` dengan `PassagesTest.kt`.

**Produces:** baris `surah awal akhir`, dan `dailyPassage(passages: List<String>, seed: Int, date: LocalDate): String`.

- [x] Tes: baris-barisnya berurutan tanpa celah dari 1:1 sampai surah 114, total 6.236 ayat, memuat `107 4 7` dan `52 1 10`. 366 hari berturut-turut di 2028 menghasilkan 366 bagian berbeda.
- [x] Buat berkasnya dari tanda ۙ pada teks Kemenag, lalu `./gradlew testDebugUnitTest` lulus.

## Task 2: Ambil dan tampilkan satu bagian

**Files:** `VerseWidget.kt`, `LockService.kt`, `layout/verse.xml`.

**Produces:** `fetch(context: Context, requested: String?)` (null berarti ayat harian), `randomPassage(context: Context): String`, `arabicText(verses: List<String>, first: Int): String`, `indonesian(context: Context): Boolean`.

- [x] Tes: `arabicText(listOf("ا"), 6)` sama dengan `"ا"`, dan `arabicText(listOf("ا", "ب"), 9)` sama dengan `"ا ﴿٩﴾ ب ﴿١٠﴾"`.
- [x] `fetch` mengambil ayat berdasarkan nomornya dan melempar kalau ada yang hilang. Disimpan sekaligus dalam satu `edit()`. Berjalan bergantian (`@Synchronized`).
- [x] Kunci tersimpan: `day`, `passage`, `surah`, `ref`, `arabic`, `translation`, `credit`.

## Task 3: Pilihan bahasa

**Files:** `LockService.kt` (`PlacedActivity`), `AndroidManifest.xml`, `values/{strings,styles}.xml`, `values-in/strings.xml`, `xml/*_widget.xml`.

**Consumes:** `indonesian(context)` dan `fetch` dari Task 2.

- [x] Dialog dua pilihan, menyimpan boolean `indonesian`. Ditutup dengan cara apa pun, widget tetap terpasang.
- [x] Setelah ditutup, `VerseWidget` memuat ulang hanya kalau `credit` yang tersimpan beda dengan bahasa pilihan atau harinya sudah ganti.
- [x] `./gradlew lintDebug` tanpa temuan.

## Task 4: Uji dan rilis

- [x] Semua butir "Pengujian" di spec, di emulator Android 17.
- [x] README, versi, dan APK 0.8.0.
