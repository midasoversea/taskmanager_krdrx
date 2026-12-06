# Dokumentasi Izin & Pembatasan Android 11

- `PACKAGE_USAGE_STATS`: Standard (membaca riwayat penggunaan aplikasi dan lalu lintas jaringan per aplikasi).
- `QUERY_ALL_PACKAGES`: Standard (menampilkan daftar aplikasi terinstal berdasarkan paket dan UID).
- **Shizuku (`UID 2000`)**: Membaca daftar proses sistem lengkap dan menjalankan `am force-stop`.
- **Root (`UID 0`)**: Membaca metrik I/O per proses dan menghentikan proses sistem inti.

Aplikasi ini tidak meminta izin `INTERNET` sehingga seluruh pemantauan berjalan 100% lokal.
