# Potreta

<p align="center">
  <img src="docs/icon.png" alt="Ikon Potreta" width="128">
</p>

Aplikasi Android untuk membubuhkan stempel waktu, tanggal, alamat, dan kode foto ke atas foto, mirip aplikasi kamera dengan cap lokasi dan jam.

## Fitur

- **Mode Galeri**: pilih beberapa foto sekaligus, lalu bubuhkan stempel. Sumber waktu bisa dari foto (EXIF `DateTimeOriginal`, fallback `lastModified`), waktu sekarang, atau manual. Alamat bisa dari GPS foto, lokasi perangkat saat ini, atau diisi manual.
- **Mode Kamera**: pratinjau CameraX dengan rasio 1:1, 3:4, 9:16, dan Full, tap-to-focus dan pengukuran eksposur, mode flash Mati/Auto/Nyala/Senter, ganti kamera depan-belakang, dan stempel langsung di pratinjau.
- **Stempel**: waktu, tanggal, alamat, dan kode foto (hash isi file).
- **Penyimpanan**: hasil disimpan ke `Pictures/Potreta` lewat MediaStore. File asli tidak diubah.
- **EXIF**: `DateTimeOriginal` tetap waktu asli foto. Opsi menyimpan koordinat di EXIF saat memotret.
- **Privasi**: tanpa iklan, analytics, akun, atau cloud. Foto dan stempel tidak pernah diunggah. Alamat otomatis butuh jaringan: koordinat dikirim ke Geocoder bawaan Android (di banyak perangkat lewat jaringan) dan, di mode galeri, ke Nominatim OpenStreetMap lewat HTTPS sebagai cadangan. Izin INTERNET hanya dipakai untuk itu. Alamat manual tidak mengirim apa pun. Kalau alamat otomatis gagal, mode kamera memakai koordinat teks dan mode galeri meminta alamat manual.

## Teknologi

- Kotlin, Jetpack Compose, Material 3
- AndroidX CameraX (Preview, ImageCapture, `UseCaseGroup` + `ViewPort`)
- minSdk 29, compileSdk 34, targetSdk 34
- AGP 8.4.0, Kotlin 1.9.23, Gradle 8.6

## Build

Butuh JDK 17 dan Android SDK (compileSdk 34).

```bash
JAVA_HOME=/path/to/jdk-17 ./gradlew assembleDebug
```

APK hasil build ada di `app/build/outputs/apk/debug/app-debug.apk`.

Jalankan unit test:

```bash
JAVA_HOME=/path/to/jdk-17 ./gradlew testDebugUnitTest
```

## Struktur singkat

- `app/src/main/java/com/nirune/potreta/camera` : layar dan logika kamera
- `app/src/main/java/com/nirune/potreta/presentation` : UI Compose dan ViewModel mode galeri
- `app/src/main/java/com/nirune/potreta/stamp` : renderer stempel, EXIF, penyimpanan, kode foto

## Lisensi

Dirilis di bawah lisensi MIT. Lihat [LICENSE](LICENSE).
