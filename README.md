# Potreta

<p align="center">
  <img src="docs/icon.png" alt="Potreta icon" width="128">
</p>

An Android app that stamps the time, date, and address onto your photos. No ads, no accounts, no cloud. The app and the stamp text come in English and Indonesian.

🇮🇩 [Baca dalam Bahasa Indonesia](#-bahasa-indonesia)

## ✨ Features

- 🖼️ **Gallery mode**: pick several photos at once, then stamp them. Time and address can be set per photo. The time can come from the photo (EXIF `DateTimeOriginal`, falling back to `lastModified`), the current time, or a manual entry. The address can come from the photo's GPS, the device's current location, or a manual entry.
- ✅ **Save checklist**: with several photos selected, saving shows a checklist so you can keep only the ones you want.
- ✂️ **Crop**: crop each gallery photo with a free frame or a locked ratio (original, 1:1, 3:4, 4:3, 9:16, 16:9). The stamp is drawn after the crop and the original file stays whole.
- 📷 **Camera mode**: a CameraX preview at 1:1, 3:4, 9:16, and full ratios, tap-to-focus with exposure metering, flash modes Off/Auto/On/Torch, front and back camera switching, and the stamp shown live on the preview.
- 🔍 **Zoom**: pinch the preview or use the quick buttons, which follow the zoom range your phone exposes to apps.
- 🧭 **Camera helpers**: a 3x3 grid, a self timer of 3, 5, or 10 seconds, and a shutter sound that stays quiet in silent or vibrate mode.
- 📝 **Stamp note**: a line of free text printed on every template.
- 📤 **Share**: right after saving, share the photo, or the whole batch, or open it.
- 🎨 **Eight templates**: Klasik, Liquid Glass, Pure Glass, Editorial, Classic Green, HUD, Minimal Corner, and VHS. One choice applies to both camera and gallery.
- 📐 **Position and size**: from the template sheet, drag the stamp anywhere on the photo, pinch or use a slider to resize it (50% to 180%, limited so it stays inside the photo), or jump to one of nine spots. One choice applies to camera and gallery, and Reset returns to the template default.
- 🪄 **Photo filters**: Original, Bright, Warm, Cool, Vintage, Faded, Black and White, and Dramatic. They show live in the camera, there is a hold-to-compare button, and the stamp is never filtered.
- 🏷️ **Potreta watermark**: the app logo and name in the bottom right corner. Optional and off by default.
- ⭐ **Favorite addresses**: save a manually typed address and reuse it with one tap, in both gallery and camera mode.
- 📍 **Nearby addresses**: pick an address from a list of places around you.
- 🌐 **Language**: follow the system, or pick English or Indonesian for the app. The stamp has its own language setting (same as the app by default), so the screens and the printed weekday, month names, and labels can differ.
- ⚙️ **Settings**: light, dark, or system mode, eight color themes, time and date format, JPEG quality, and coordinates in EXIF.
- 💾 **Storage**: results are saved to `Pictures/Potreta` through MediaStore. The original file is left untouched.
- 🧾 **EXIF**: `DateTimeOriginal` stays the photo's original time. Optionally stores coordinates in the EXIF when shooting.
- 🔒 **Privacy**: photos and stamps are never uploaded. See the Privacy section below.

## 📥 Download

1. Open the [Releases](https://github.com/Nirune/Potreta/releases/latest) page.
2. Download `app-release.apk`, open it, and allow "install from unknown sources" if asked.
3. Needs Android 10 (API 29) or newer.

The APK is signed with the debug key so it can be sideloaded without keeping a private keystore in a public repo. A newer version installs straight over an older one.

## 🎨 Templates

| Template | Look |
|----------|------|
| Klasik | Time pill, date, address, and photo code with a yellow accent |
| Liquid Glass | Glass panel over a blurred copy of the photo |
| Pure Glass | Clear glass with thin line icons |
| Editorial | White monochrome, big time, thin rules |
| Classic Green | Serif panel in forest green |
| HUD | Time capsule with a cyan arc and a slanted address panel |
| Minimal Corner | Small white block in the top right corner |
| VHS | Camcorder on-screen display with a red and cyan tape ghost |

## ⚙️ Settings

The gear icon on the gallery screen opens a list of categories:

- 🌗 **Appearance**: System, Light, or Dark mode, and the Potreta, Catetan, Catppuccin, Tokyo Night, Rosé Pine, Gruvbox, Kanagawa, One Dark, or Ayu theme.
- 🕒 **Stamp**: 24 or 12 hour time, date style (template default, short, long, or numeric), and the watermark.
- 📷 **Camera**: 3x3 grid, shutter sound, and saving GPS coordinates in EXIF.
- 💾 **Storage**: JPEG quality High (95), Medium (85), or Data saver (70).
- 🌐 **Language**: the app language (System, Bahasa Indonesia, or English) and a separate stamp language (same as the app, Bahasa Indonesia, or English).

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

Needs JDK 17 and the Android SDK (compileSdk 34).

```bash
JAVA_HOME=/path/to/jdk-17 ./gradlew assembleDebug
```

The built APK is at `app/build/outputs/apk/debug/app-debug.apk`. For a release APK:

```bash
JAVA_HOME=/path/to/jdk-17 ./gradlew assembleRelease
```

It lands in `app/build/outputs/apk/release/app-release.apk`. Run the unit tests with:

```bash
JAVA_HOME=/path/to/jdk-17 ./gradlew testDebugUnitTest
```

## 🗂️ Layout

- `app/src/main/java/com/nirune/potreta/camera`: camera screen and logic
- `app/src/main/java/com/nirune/potreta/presentation`: Compose UI, the settings pages, and the gallery mode ViewModel
- `app/src/main/java/com/nirune/potreta/stamp`: stamp renderer, filters, settings, language, EXIF, storage, photo code
- `app/src/main/res/values` (English) and `values-in` (Indonesian): all UI strings

## 📄 License

Released under the MIT license. See [LICENSE](LICENSE).

---

## 🇮🇩 Bahasa Indonesia

Aplikasi Android untuk menambahkan stempel waktu, tanggal, dan alamat ke foto. Tanpa iklan, tanpa akun, tanpa cloud. Aplikasi dan teks stempel tersedia dalam bahasa Inggris dan Indonesia.

### ✨ Fitur

- 🖼️ **Mode Galeri**: pilih beberapa foto sekaligus, lalu bubuhkan stempel. Waktu dan alamat bisa diatur per foto. Sumber waktu: foto (EXIF `DateTimeOriginal`, fallback `lastModified`), waktu sekarang, atau manual. Sumber alamat: GPS foto, lokasi perangkat saat ini, atau manual.
- ✅ **Checklist simpan**: kalau foto yang dipilih lebih dari satu, tombol simpan menampilkan daftar centang supaya bisa memilih foto mana yang disimpan.
- ✂️ **Potong foto**: potong tiap foto di galeri dengan bingkai bebas atau rasio terkunci (asli, 1:1, 3:4, 4:3, 9:16, 16:9). Stempel digambar setelah dipotong dan file asli tetap utuh.
- 📷 **Mode Kamera**: pratinjau CameraX dengan rasio 1:1, 3:4, 9:16, dan Full, tap-to-focus dan pengukuran eksposur, flash Mati/Auto/Nyala/Senter, ganti kamera depan-belakang, dan stempel langsung di pratinjau.
- 🔍 **Zoom**: cubit pratinjau atau pakai tombol cepat yang mengikuti rentang zoom yang dibuka HP untuk aplikasi.
- 🧭 **Bantuan kamera**: garis bantu 3x3, timer 3, 5, atau 10 detik, dan suara rana yang diam saat HP senyap atau getar.
- 📝 **Catatan stempel**: satu teks bebas yang tercetak di semua templat.
- 📤 **Bagikan**: setelah menyimpan, bagikan foto (atau seluruh batch) atau buka hasilnya.
- 🎨 **Delapan templat**: Klasik, Liquid Glass, Pure Glass, Editorial, Classic Green, HUD, Minimal Corner, dan VHS. Satu pilihan berlaku untuk kamera dan galeri.
- 📐 **Posisi dan ukuran**: dari sheet templat, geser stempel ke mana saja di foto, cubit atau pakai slider untuk mengubah ukuran (50% sampai 180%, dibatasi agar tetap di dalam foto), atau lompat ke salah satu dari sembilan titik. Satu pilihan berlaku untuk kamera dan galeri, dan Atur ulang mengembalikan posisi bawaan templat.
- 🪄 **Filter foto**: Asli, Cerah, Hangat, Sejuk, Vintage, Pudar, Hitam Putih, dan Dramatis. Hasilnya terlihat langsung di kamera, ada tombol "Tahan untuk bandingkan", dan stempel tidak ikut terkena filter.
- 🏷️ **Watermark Potreta**: logo dan nama aplikasi di pojok kanan bawah. Opsional dan mati secara bawaan.
- ⭐ **Alamat favorit**: simpan alamat yang diketik manual, lalu pakai lagi dengan satu ketukan, di Mode Galeri dan Kamera.
- 📍 **Alamat terdekat**: pilih alamat dari daftar tempat di sekitar lokasi.
- 🌐 **Bahasa**: ikuti sistem, atau pilih Inggris atau Indonesia untuk aplikasi. Stempel punya pengaturan bahasa sendiri (bawaannya sama dengan aplikasi), jadi layar dan nama hari, nama bulan, serta label yang tercetak bisa berbeda.
- ⚙️ **Pengaturan**: mode terang, gelap, atau sistem, delapan tema warna, format jam dan tanggal, kualitas JPEG, dan koordinat di EXIF.
- 💾 **Penyimpanan**: hasil masuk ke `Pictures/Potreta` lewat MediaStore. File asli tidak diubah.
- 🧾 **EXIF**: `DateTimeOriginal` tetap waktu asli foto. Koordinat bisa disimpan di EXIF saat memotret (opsional).
- 🔒 **Privasi**: foto dan stempel tidak pernah diunggah. Alamat otomatis dan alamat terdekat butuh jaringan: koordinat dikirim ke Geocoder bawaan Android, Nominatim OpenStreetMap (cadangan di mode galeri), dan Overpass API (alamat terdekat). Alamat manual tidak mengirim apa pun.

### 📥 Unduh

1. Buka halaman [Releases](https://github.com/Nirune/Potreta/releases/latest).
2. Unduh `app-release.apk`, buka, lalu izinkan "install dari sumber tidak dikenal" kalau diminta.
3. Butuh Android 10 (API 29) atau lebih baru.

### 🔨 Build

Butuh JDK 17 dan Android SDK (compileSdk 34). Perintahnya sama dengan bagian Build di atas: `./gradlew assembleDebug` untuk APK debug, `./gradlew assembleRelease` untuk APK release, dan `./gradlew testDebugUnitTest` untuk unit test.
