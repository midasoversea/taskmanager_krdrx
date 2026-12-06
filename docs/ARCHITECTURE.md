# Arsitektur System Task Manager

Aplikasi dibangun menggunakan **Kotlin**, **Jetpack Compose (Material 3)**, dan pola **MVVM + Clean Architecture**:
- `core/`: Tipe dasar, manajemen dispatcher coroutine, dan enum `PrivilegeMode` (`STANDARD`, `SHIZUKU`, `ROOT`).
- `ui/`: Tema Hijau Tosca, komponen grafik garis bergaya Windows 11, dan shell navigasi responsif.
