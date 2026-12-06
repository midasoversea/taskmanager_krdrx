# Changelog

## [0.2.0-phase2] - 2026-12-06
### Added
- Mesin pembaca hardware real-time (`SystemHardwareMonitor.kt`) untuk CPU, RAM, Storage, Network, Battery, dan GPU.
- Grafik garis real-time Windows 11 untuk RAM, Network, Battery, Storage, dan CPU (menampilkan `N/A` jika sensor diblokir SELinux Android 11).
- Layar lengkap `System Information` (Model, Android SDK, Kernel `Os.uname()`, SoC, GPU OpenGL ES, Resolusi Layar, RAM, Storage, dan Baterai).
- Pengaturan `Refresh Interval` (500 ms, 1 detik, 2 detik, 5 detik) pada menu Settings.

## [0.1.0-phase1] - 2026-12-06
### Added
- Inisialisasi struktur proyek Android Kotlin + Jetpack Compose + Material 3 (`com.krdrx.systemtaskmanager`).
