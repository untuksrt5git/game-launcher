# Gamer Launcher 2.0

Launcher Android khusus gaming ala Daijisho: game dikelompokkan **per platform**, tiap platform punya folder ROM, emulator, dan cara membuka game (launch profile) sendiri.

## Fitur
- **Platform**: NES, SNES, GB/GBC/GBA, NDS, 3DS, N64, GameCube, Wii, Switch, PS1, PS2, PSP, Vita, Dreamcast, Genesis, SMS, Game Gear, Arcade.
- **Folder ROM utama**: pilih sekali (mis. `Roms`), subfolder `psp`, `ps2`, `gba`, `gamecube`, dst otomatis jadi platform. Atau atur folder tiap platform lewat ⚙️.
- **Launch profile**: game dibuka langsung di emulator (PPSSPP, Dolphin, NetherSX2, DuckStation, melonDS, Lime3DS/Citra, Eden/Yuzu, Flycast, RetroArch + core, dll). Jika intent tidak didukung, emulatornya saja yang dibuka.
- **Cover**: gambar bernama sama dengan ROM (di folder ROM), atau unduh dari Libretro Thumbnails (butuh internet, nama ROM standar No-Intro).
- Pencarian global & per platform, favorit, terakhir dimainkan, kartu "Lanjutkan bermain".
- Game & aplikasi Android juga ada (tab Android / Aplikasi). Tekan lama untuk favorit / tandai manual.
- Suara 8-bit, getar, layar PRESS START, notifikasi Game Mode, level & achievement.
- Bisa dijadikan launcher utama (Home).

## Build APK
GitHub Actions: push repo -> tab **Actions** -> **Build APK** -> unduh artifact `GamerLauncher-apk`.
Android Studio: Open folder ini -> Run.

## Catatan
- Nama class/extra tiap emulator bisa berubah antar versi. Kalau game tidak langsung jalan, laporkan emulator & versinya agar profilnya bisa disesuaikan.
- RetroArch butuh jalur file asli; hanya ROM di penyimpanan internal/SD yang didukung, dan core harus sudah diunduh.
