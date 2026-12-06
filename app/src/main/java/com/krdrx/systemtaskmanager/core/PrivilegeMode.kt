package com.krdrx.systemtaskmanager.core

enum class PrivilegeMode(val label: String, val description: String) {
    STANDARD("Standard", "Akses API standar Android (tanpa Shizuku/Root)"),
    SHIZUKU("Shizuku", "Akses shell ADB (UID 2000) via Shizuku"),
    ROOT("Root", "Akses superuser penuh (UID 0)")
}

enum class ThemeMode(val label: String) {
    SYSTEM("Follow System"),
    LIGHT("Light Mode"),
    DARK("Dark Mode")
}

enum class AccentPreset(val label: String, val lightPrimary: Long, val darkPrimary: Long) {
    TURQUOISE("Turquoise (Default)", 0xFF00796B, 0xFF26A69A),
    MINT_TEAL("Mint Teal", 0xFF00897B, 0xFF4DB6AC),
    DEEP_CYAN("Deep Cyan", 0xFF00838F, 0xFF4DD0E1)
}
