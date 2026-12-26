# Rancangan widget 0.8.0: ayat utuh dan terjemahan Indonesia

Status: disetujui Nang pada 26 Desember 2026, dengan dua perubahan. Tap ayat untuk membuka quran.com disimpan dulu, jadi tap di ayat tetap tidak melakukan apa-apa. Tombol ayat sebelumnya tidak dipakai.

## Tujuan

Widget dibaca sekilas, puluhan kali sehari, tiap kali HP dibuka. Karena itu setiap tampilan harus bermakna walau dibaca sendirian, dan dalam bahasa yang langsung dipahami.

Yang dianggap gagal, walau secara teknis jalan: ada ayat yang artinya terbalik karena kepotong, atau widget jadi ramai tombol.

## Yang dilihat dan dilakukan

Medium:

```
┌──────────────────────────────────────────┐
│   فَوَيْلٌ لِّلْمُصَلِّينَ ﴿٤﴾ ٱلَّذِينَ هُمْ عَن ...  │
│                                          │
│ Celakalah orang-orang yang melaksanakan  │
│ salat, (yaitu) yang lalai terhadap       │
│ salatnya, yang berbuat riya, dan enggan  │
│ (memberi) bantuan.                       │
│                                          │
│ Al-Ma'un  107:4-7                (⧉) (⤮) │
└──────────────────────────────────────────┘
```

Tombol di semua ukuran tetap dua: salin dan acak. Tap di teks ayat tidak melakukan apa-apa.

Saat widget ditaruh, atau lewat menu setelan widget di layar utama:

```
┌─────────────────────────┐
│ Bahasa terjemahan       │
│  (•) Indonesia          │
│  ( ) English            │
└─────────────────────────┘
```

### 1. Ayat utuh

- Satuan yang tampil berubah dari satu ayat menjadi satu bagian: satu ayat, atau beberapa ayat yang bersambung.
- Sambungan diambil dari tanda waqaf "lā" (ۙ, jangan berhenti) di ujung ayat pada mushaf standar Kemenag. Ayat yang berakhir dengan tanda itu digabung dengan ayat berikutnya, selama masih satu surah.
- Hasil hitungan dari seluruh teks: 5.213 bagian. 4.519 berisi satu ayat, 694 berisi beberapa ayat (total 1.717 ayat). Yang terpanjang 10 ayat (52:1-10) dan hanya 15 bagian yang lebih dari 5 ayat, jadi tidak perlu batas panjang. Widget sudah bisa di-scroll.
- Arab digabung jadi satu paragraf dengan nomor ayat di antaranya. Ayat tunggal tampil tanpa nomor, seperti sekarang.
- Terjemahan digabung jadi satu paragraf tanpa nomor. Rujukannya jadi `107:4-7`.
- Ayat harian, acak, dan ganti saat layar terkunci semuanya memilih dari 5.213 bagian ini. Ayat harian tetap tidak berulang dalam setahun.

### 2. Terjemahan Indonesia

- Pilihan: Indonesia (Kemenag) atau English (Sahih International). Berlaku untuk semua widget yang terpasang, karena semuanya memang menampilkan ayat yang sama.
- Sebelum dipilih, bahasa mengikuti bahasa HP: Indonesia kalau HP berbahasa Indonesia, selain itu English. Ini juga yang berlaku untuk widget yang sudah terpasang dari 0.7.0.
- Tap satu pilihan langsung menyimpan dan menutup dialog. Menekan kembali berarti memakai pilihan yang sedang aktif, dan widget tetap terpasang.
- Setelah bahasa diganti, bagian yang sedang tampil diambil ulang dalam bahasa baru.
- Teks antarmuka (Tersalin, Memuat, dan seterusnya) mengikuti bahasa HP lewat `values-in`, terpisah dari bahasa terjemahan.
- Teks yang disalin menyebut sumbernya: `(Terjemahan Kemenag, EQuran.id)` atau `(Sahih International)`.

## Pendekatan yang dipertimbangkan

### Sumber sambungan ayat

| Cara | Untung rugi |
|---|---|
| **Tanda waqaf lā Kemenag** (dipilih) | Ditentukan ulama, seragam untuk seluruh Al-Qur'an. Mushaf IndoPak sepakat di 982 dari 1.023 tandanya. |
| Tanda baca di terjemahan | Tebakan. Dari 1.027 ayat Sahih International yang tidak berakhir titik, hanya 683 yang juga bertanda lā. |
| Per ruku' (pembagian tema) | Bermakna, tapi terlalu panjang untuk dibaca sekilas. |

### Sumber teks

| Cara | Untung rugi |
|---|---|
| A. Semua dari alquran.cloud | Satu permintaan, sekitar 1,4 KB untuk 10 ayat. Terjemahan Indonesianya versi lama ("Maka kecelakaanlah..."). |
| **B. Arab dan Inggris dari alquran.cloud, Indonesia dari EQuran.id** (dipilih) | Bahasa Kemenag yang baru ("Celakalah..."). Biayanya satu permintaan tambahan ke layanan kedua, rata-rata 24 KB tiap ganti ayat karena API-nya mengirim satu surah penuh. Kira-kira 1,2 MB sehari untuk 50 kali kunci. |
| C. Semua teks dimasukkan ke APK | Tanpa internet sama sekali dan paling cepat. Terhalang izin: terjemahan di Tanzil cuma untuk nonkomersial, EQuran.id menyatakan terjemahannya berhak cipta, dan repo ini publik dengan lisensi MIT. |

Alasan memilih B: isi utama widget ini terjemahan yang dibaca sekilas, jadi kualitas bahasanya sepadan dengan 24 KB. Syarat EQuran.id mengizinkan API-nya dipakai untuk membuat aplikasi dengan penggunaan wajar, dan meminta sumbernya dicantumkan saat konten dibagikan.

Kalau Nang lebih suka A, yang berubah cuma fungsi pengambil data dan nama sumber di teks salinan.

## Cara membuatnya

- `res/raw/passages.txt`: 5.213 baris berisi `surah awal akhir`, misalnya `107 4 7`. Dibuat sekali dari teks Kemenag. Tidak ada perhitungan sambungan di HP.
- Pengambilan: `alquran.cloud/v1/surah/107/editions/quran-uthmani,en.sahih?offset=3&limit=4`. Untuk Indonesia, edisinya cukup `quran-uthmani`, ditambah `equran.id/api/v2/surat/107`, lalu ambil ayat 4 sampai 7 dan `namaLatin`. Bagian dianggap berhasil hanya kalau semua permintaannya berhasil dan jumlah ayatnya cocok. Kalau gagal, ayat lama dipertahankan seperti sekarang.
- Setelah update dari 0.7.0, satu bagian baru langsung diambil, karena ayat yang tersimpan masih format lama.
- Pengambilan data berjalan satu per satu, supaya permintaan lama tidak menimpa hasil dalam bahasa yang baru dipilih.
- `PlacedActivity` berubah dari tidak terlihat menjadi dialog pilihan sistem, dan tetap menyalakan `LockService`. Ketiga berkas `*_widget.xml` ditambah `widgetFeatures="reconfigurable"`.
- Versi 0.8.0, versionCode 9. README ikut diperbarui, termasuk asal daftar sambungan dan sumber terjemahan.

## Di luar rancangan ini

Tap ayat untuk membuka konteksnya di quran.com (disimpan untuk nanti), tombol ayat sebelumnya, offline penuh, mode berurutan, ayat di layar kunci, bagikan sebagai gambar, murottal, dan daftar favorit permanen.

Ayat utuh di web dan aplikasi desktop menyusul di hari yang sama atas permintaan Nang, dengan daftar bagian yang sama. Pilihan bahasa tetap hanya di widget.

## Keterbatasan yang diketahui

- Ada 129 ayat yang terjemahan Kemenag-nya tidak berakhir dengan tanda titik dan juga tidak bertanda lā, misalnya 80:12 dan 89:6. Ayat ini tidak disambung ke ayat berikutnya.
- Teks Arab ayat pertama surah tetap membawa basmalah, karena begitu data alquran.cloud. Ini sudah terjadi di versi sekarang.
- Urutan ayat harian berubah dari 0.7.0, karena sekarang yang diacak bagian, bukan ayat.

## Pengujian

Tes otomatis:
- Daftar bagian mencakup 6.236 ayat, masing-masing tepat sekali dan berurutan, dan memuat `107 4 7`.
- Ayat harian tidak berulang dalam setahun.
- Teks Arab gabungan: ayat tunggal tanpa nomor, ayat bersambung dengan nomor setelah tiap ayat.

Di emulator Android 17, dengan ukuran layar A57:
- Bagian 107:4-7 tampil utuh, dan nomor ayat Arab tergambar benar di antara ayat.
- 52:1-10 bisa di-scroll sampai habis di ukuran small.
- Tap di teks ayat tidak mengubah apa pun.
- Dialog bahasa: saat menaruh widget, saat menekan kembali, dan saat diganti belakangan.
- Timpa 0.7.0 dengan widget terpasang: widget tetap ada dan langsung terisi.
- Ulangi uji kunci layar, restart, dan offline dari 0.7.0.

Yang hanya bisa dipastikan di HP Nang: apakah One UI 9 menampilkan menu setelan widget untuk mengganti bahasa. Kalau tidak, caranya hapus lalu taruh ulang widgetnya.
