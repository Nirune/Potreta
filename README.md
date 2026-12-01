# Potreta

<p align="center">
  <img src="docs/icon.png" alt="Ikon Potreta" width="128">
</p>

Aplikasi Android untuk menambahkan stempel waktu, tanggal, dan alamat ke foto. Tanpa iklan, tanpa akun, tanpa cloud.

## ✨ Fitur

- 🖼️ **Mode Galeri**: pilih beberapa foto sekaligus, lalu bubuhkan stempel. Waktu dan alamat bisa diatur per foto. Sumber waktu: foto (EXIF `DateTimeOriginal`, fallback `lastModified`), waktu sekarang, atau manual. Sumber alamat: GPS foto, lokasi perangkat saat ini, atau manual.
- 📷 **Mode Kamera**: pratinjau CameraX dengan rasio 1:1, 3:4, 9:16, dan Full, tap-to-focus dan pengukuran eksposur, flash Mati/Auto/Nyala/Senter, ganti kamera depan-belakang, dan stempel langsung di pratinjau.
- 🎨 **Delapan templat**: Klasik, Liquid Glass, Pure Glass, Editorial, Classic Green, HUD, Minimal Corner, dan VHS. Satu pilihan berlaku untuk kamera dan galeri.
- 🪄 **Filter foto**: Asli, Cerah, Hangat, Sejuk, Vintage, Pudar, Hitam Putih, dan Dramatis. Hasilnya terlihat langsung di kamera, ada tombol "Tahan untuk bandingkan", dan stempel tidak ikut terkena filter.
- 🏷️ **Watermark Potreta**: logo dan nama aplikasi di pojok kanan bawah. Opsional dan mati secara bawaan.
- ⭐ **Alamat favorit**: simpan alamat yang diketik manual, lalu pakai lagi dengan satu ketukan, di Mode Galeri dan Kamera.
- 📍 **Alamat terdekat**: pilih alamat dari daftar tempat di sekitar lokasi.
- ⚙️ **Pengaturan**: mode terang, gelap, atau sistem, delapan tema warna, format jam dan tanggal, kualitas JPEG, dan koordinat di EXIF.
- 💾 **Penyimpanan**: hasil masuk ke `Pictures/Potreta` lewat MediaStore. File asli tidak diubah.
- 🧾 **EXIF**: `DateTimeOriginal` tetap waktu asli foto. Koordinat bisa disimpan di EXIF saat memotret (opsional).
- 🔒 **Privasi**: foto dan stempel tidak pernah diunggah. Lihat bagian Privasi di bawah.

## 📥 Unduh

1. Buka halaman [Releases](https://github.com/Nirune/Potreta/releases/latest).
2. Unduh `app-release.apk`, buka, lalu izinkan "install dari sumber tidak dikenal" kalau diminta.
3. Butuh Android 10 (API 29) atau lebih baru.

APK ditandatangani dengan debug key supaya bisa dipasang tanpa menyimpan keystore pribadi di repo publik. Versi baru bisa langsung menimpa versi lama.

## 🎨 Templat

| Templat | Gaya |
|---------|------|
| Klasik | Pil jam, tanggal, alamat, dan kode foto dengan aksen kuning |
| Liquid Glass | Panel kaca dengan latar foto yang diburamkan |
| Pure Glass | Kaca bening dengan ikon garis tipis |
| Editorial | Putih monokrom, jam besar, garis tipis |
| Classic Green | Panel serif hijau hutan |
| HUD | Kapsul jam dengan busur cyan dan panel alamat miring |
| Minimal Corner | Blok kecil putih di pojok kanan atas |
| VHS | Tampilan layar camcorder dengan efek bayangan merah dan cyan |

## ⚙️ Pengaturan

Ikon gerigi di layar Galeri membuka daftar kategori:

- 🌗 **Tampilan**: mode Sistem, Terang, atau Gelap, dan tema Potreta, Catetan, Catppuccin, Tokyo Night, Rosé Pine, Gruvbox, Kanagawa, One Dark, atau Ayu.
- 🕒 **Stempel**: jam 24 atau 12 jam, format tanggal (sesuai templat, singkat, lengkap, atau angka), dan watermark.
- 📷 **Kamera**: simpan koordinat GPS di EXIF.
- 💾 **Penyimpanan**: kualitas JPEG Tinggi (95), Sedang (85), atau Hemat (70).

## 🔒 Privasi

Tanpa iklan, analytics, akun, atau cloud. Foto dan stempel tidak pernah diunggah.

Fitur alamat otomatis dan alamat terdekat butuh jaringan, dan izin INTERNET hanya dipakai untuk itu:

- Alamat otomatis: koordinat dikirim ke Geocoder bawaan Android (di banyak perangkat lewat jaringan) dan, di mode galeri, ke Nominatim OpenStreetMap lewat HTTPS sebagai cadangan.
- Alamat terdekat: koordinat dikirim ke Overpass API (OpenStreetMap) lewat HTTPS untuk mencari tempat di sekitar.
- Alamat manual tidak mengirim apa pun.

Kalau alamat otomatis gagal, mode kamera memakai koordinat teks dan mode galeri meminta alamat manual.

## 🧰 Teknologi

- Kotlin, Jetpack Compose, Material 3
- AndroidX CameraX (Preview, ImageCapture, `UseCaseGroup` + `ViewPort`)
- minSdk 29, compileSdk 34, targetSdk 34
- AGP 8.4.0, Kotlin 1.9.23, Gradle 8.6

## 🔨 Build

Butuh JDK 17 dan Android SDK (compileSdk 34).

```bash
JAVA_HOME=/path/to/jdk-17 ./gradlew assembleDebug
```

APK hasil build ada di `app/build/outputs/apk/debug/app-debug.apk`. Untuk APK release:

```bash
JAVA_HOME=/path/to/jdk-17 ./gradlew assembleRelease
```

Jalankan unit test:

```bash
JAVA_HOME=/path/to/jdk-17 ./gradlew testDebugUnitTest
```

## 🗂️ Struktur singkat

- `app/src/main/java/com/nirune/potreta/camera`: layar dan logika kamera
- `app/src/main/java/com/nirune/potreta/presentation`: UI Compose, halaman pengaturan, dan ViewModel mode galeri
- `app/src/main/java/com/nirune/potreta/stamp`: renderer stempel, filter, pengaturan, EXIF, penyimpanan, kode foto

## 📄 Lisensi

Dirilis di bawah lisensi MIT. Lihat [LICENSE](LICENSE).

---

## 🌐 English

An Android app that stamps the time, date, and address onto your photos. No ads, no accounts, no cloud.

## ✨ Features

- 🖼️ **Gallery mode**: pick several photos at once, then stamp them. Time and address can be set per photo. The time can come from the photo (EXIF `DateTimeOriginal`, falling back to `lastModified`), the current time, or a manual entry. The address can come from the photo's GPS, the device's current location, or a manual entry.
- 📷 **Camera mode**: a CameraX preview at 1:1, 3:4, 9:16, and full ratios, tap-to-focus with exposure metering, flash modes Off/Auto/On/Torch, front and back camera switching, and the stamp shown live on the preview.
- 🎨 **Eight templates**: Klasik, Liquid Glass, Pure Glass, Editorial, Classic Green, HUD, Minimal Corner, and VHS. One choice applies to both camera and gallery.
- 🪄 **Photo filters**: Asli (original), Cerah (bright), Hangat (warm), Sejuk (cool), Vintage, Pudar (faded), Hitam Putih (black and white), and Dramatis (dramatic). They show live in the camera, there is a hold-to-compare button, and the stamp is never filtered.
- 🏷️ **Potreta watermark**: the app logo and name in the bottom right corner. Optional and off by default.
- ⭐ **Favorite addresses**: save a manually typed address and reuse it with one tap, in both gallery and camera mode.
- 📍 **Nearby addresses**: pick an address from a list of places around you.
- ⚙️ **Settings**: light, dark, or system mode, eight color themes, time and date format, JPEG quality, and coordinates in EXIF.
- 💾 **Storage**: results are saved to `Pictures/Potreta` through MediaStore. The original file is left untouched.
- 🧾 **EXIF**: `DateTimeOriginal` stays the photo's original time. Optionally stores coordinates in the EXIF when shooting.
- 🔒 **Privacy**: photos and stamps are never uploaded. See the Privacy section below.

## 📥 Download

1. Open the [Releases](https://github.com/Nirune/Potreta/releases/latest) page.
2. Download `app-release.apk`, open it, and allow "install from unknown sources" if asked.
3. Needs Android 10 (API 29) or newer.

The APK is signed with the debug key so it can be sideloaded without keeping a private keystore in a public repo. A newer version installs straight over an older one.

## ⚙️ Settings

The gear icon on the gallery screen opens a list of categories:

- 🌗 **Tampilan (Appearance)**: System, Light, or Dark mode, and the Potreta, Catetan, Catppuccin, Tokyo Night, Rosé Pine, Gruvbox, Kanagawa, One Dark, or Ayu theme.
- 🕒 **Stempel (Stamp)**: 24 or 12 hour time, date style (per template, short, long, or numeric), and the watermark.
- 📷 **Kamera (Camera)**: save GPS coordinates in EXIF.
- 💾 **Penyimpanan (Storage)**: JPEG quality High (95), Medium (85), or Saver (70).

## 🔒 Privacy

No ads, analytics, accounts, or cloud. Photos and stamps are never uploaded.

Automatic addresses and nearby addresses need a network, and the INTERNET permission is used only for that:

- Automatic address: coordinates are sent to Android's built-in Geocoder (over the network on many devices) and, in gallery mode, to Nominatim OpenStreetMap over HTTPS as a fallback.
- Nearby addresses: coordinates are sent to the Overpass API (OpenStreetMap) over HTTPS to look up places around you.
- A manual address sends nothing.

If the automatic address fails, camera mode falls back to the coordinates as text and gallery mode asks for a manual address.

## 🧰 Technology

- Kotlin, Jetpack Compose, Material 3
- AndroidX CameraX (Preview, ImageCapture, `UseCaseGroup` + `ViewPort`)
- minSdk 29, compileSdk 34, targetSdk 34
- AGP 8.4.0, Kotlin 1.9.23, Gradle 8.6

## 🔨 Build

Needs JDK 17 and the Android SDK (compileSdk 34). The commands are the same as in the Indonesian section above.

The built APK is at `app/build/outputs/apk/debug/app-debug.apk`, and `assembleRelease` writes `app/build/outputs/apk/release/app-release.apk`.

## 🗂️ Layout

- `app/src/main/java/com/nirune/potreta/camera`: camera screen and logic
- `app/src/main/java/com/nirune/potreta/presentation`: Compose UI, the settings pages, and the gallery mode ViewModel
- `app/src/main/java/com/nirune/potreta/stamp`: stamp renderer, filters, settings, EXIF, storage, photo code

## 📄 License

Released under the MIT license. See [LICENSE](LICENSE).
