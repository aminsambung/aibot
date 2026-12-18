# Forex AI Analyst (Android)

Analisa forex/emas multi time frame (M5, M30, H1, H4): data harga dari Twelve Data, keputusan BUY/SELL/WAIT dari Gemini.

## Build
- GitHub Actions: push ke GitHub, buka tab Actions > Build APK, unduh artifact `ForexAIAnalyst-debug`.
- Android Studio: File > Open folder ini, tunggu sync, Run. (JDK 17, compileSdk 34)

## Pakai
Tab Pengaturan: isi API key Twelve Data + Gemini, simpan. Tab Analisa: pilih pair, tekan Analisa.
Model Gemini bisa diganti (tombol "Ambil daftar model dari akun saya").
