<div align="center">

# 🔋 AutoUltraSaver (Oto Ultra Tasarruf)

**Smart Android battery automation that monitors your daily screen time and battery level/temperature, automatically switching to Ultra / Maximum or Standard Battery Saver.**

![Platform](https://img.shields.io/badge/Platform-Android-3DDC84?style=for-the-badge&logo=android&logoColor=white)
![Language](https://img.shields.io/badge/Kotlin-2.x-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)
![UI](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white)
![MinSDK](https://img.shields.io/badge/Min%20SDK-29%20(Android%2010)-059669?style=for-the-badge)
![TargetSDK](https://img.shields.io/badge/Target%20SDK-36-064E3B?style=for-the-badge)

[![Download APK](https://img.shields.io/badge/Download%20APK-v2.11%20(Releases)-059669?style=for-the-badge&logo=github)](https://github.com/hannxpark000/AutoUltraSaver/releases/latest)

**Language / Dil:** [🇬🇧 English](#-english) • [🇹🇷 Türkçe](#-türkçe)

</div>

---

## 🇬🇧 English

### ⬇️ Download (APK)

Download the latest signed APK directly from **[GitHub Releases](https://github.com/hannxpark000/AutoUltraSaver/releases/latest)**.

---

### 📱 Screenshots

<p align="center">
  <table>
    <tr>
      <td align="center"><b>Home &amp; Circular Gauge</b></td>
      <td align="center"><b>App Usage &amp; 7-Day Chart</b></td>
      <td align="center"><b>Navigation Drawer</b></td>
    </tr>
    <tr>
      <td><img src="docs/screenshots/home_clean.png" width="240" alt="Home"/></td>
      <td><img src="docs/screenshots/stats_clean.png" width="240" alt="Stats"/></td>
      <td><img src="docs/screenshots/drawer_clean.png" width="240" alt="Drawer"/></td>
    </tr>
    <tr>
      <td align="center"><b>Battery &amp; Smart Conditions</b></td>
      <td align="center"><b>Schedule, Alerts &amp; Theme</b></td>
      <td align="center"></td>
    </tr>
    <tr>
      <td><img src="docs/screenshots/conditions_clean.png" width="240" alt="Conditions"/></td>
      <td><img src="docs/screenshots/settings_clean.png" width="240" alt="Settings"/></td>
      <td></td>
    </tr>
  </table>
</p>

---

### ✨ Key Features

- **Digital Wellbeing-Accurate Tracking (`UsageEvents`)**: Excludes launchers, system UI, and AOD packages to accurately measure daily screen-on time, unlock count, average session length, pace vs. weekly average, charging screen time, hourly 4-hour blocks, and 7/30-day app & monthly summaries.
- **Visual Over-Limit Alert & Staged Protection**: When your daily screen-time limit is exceeded, the progress ring turns red and launches a themed countdown screen (5 / 10 / 30 s, optional custom message). Supports **Ultra / Maximum Mode**, **Standard Saver**, and **Staged Mode** (Standard Saver first, Ultra +15 min later).
- **Per-App & Group Quotas + Focus Lock**: Set individual daily limits per app, shared **App Group Limits** (e.g., Social Media), **+30m Today** quick extension, **Unused Time Rollover** (up to +60m), and **Focus Lock** (Math or 4-digit PIN) to guard snoozing and limit raises.
- **Battery Level Automation & Charge Guard**:
  - Automatically enable **Standard Battery Saver** below 15%–30%, or **Ultra / Maximum Mode** below 5%–20%.
  - **Charge Guard Alert** notifies once when charging reaches 80% / 85% / 90%; auto-disables Standard Battery Saver when plugged in and re-evaluates on unplug.
- **Smart Conditions & Context Rules**:
  - Pause while charging, during phone calls, **Car Mode**, camera, or navigation apps, and while Bluetooth audio is connected (with **specific device pinning**).
  - Battery temperature trigger (42°C+), active hours schedule, **Break / Lunch Exception Window**, **Night Idle Protection**, **Wi-Fi SSID Profile Automation**, **Auto DND**, weekend limit, vacation/freeze mode, and exempt apps list.
  - Automatic return to normal mode and daily reset at your chosen hour (`00:00` / `02:00` / `04:00` / `06:00`).
- **Low Background Battery Drain**: Cancels periodic alarms when the screen is off and uses adaptive Doze-friendly scheduling (5 min → 2 min → 1 min) while the screen is on.
- **Modern UI, Widgets & Extras**:
  - **Bottom Navigation**, searchable expandable accordion cards, Material 3, **Material You Dynamic Color** (Android 12+), **AMOLED Pure Black**, Circular/Linear gauge, and **Quick Focus / Pomodoro Timer** (25m / 45m).
  - **4x2 & 2x1 Mini Home Widgets** (Emerald / AMOLED / Glass themes, optional ETA), **Auto Ultra** & **Freeze Mode** Quick Settings tiles, **Custom Profiles**, **Condition Simulator**, **JSON backup & weekly SAF auto-backup**, **CSV & PNG weekly summary share**, **Activity Log export**, **English / Turkish** UI, in-app **GitHub Release updater**, and **Feedback (GitHub Issue / Email)**.

---

### 🌍 Supported Interfaces

| Brand / UI | Ultra / Maximum Mode | Standard Battery Saver | Status |
|---|---|---|---|
| **Xiaomi / Redmi / POCO (HyperOS / MIUI)** | `com.miui.powercenter.SUPERPOWER_SAVE` + Accessibility | `low_power` | ✅ Tested |
| **Samsung (One UI)** | `BATTERY_SAVER_SETTINGS` + Maximum Power Saving | `low_power` | ✅ Tested |
| **Other Android Devices** *(OPPO, OnePlus, Realme, Huawei, Honor, Pixel/AOSP)* | Experimental screen/switch matching | `low_power` | 🧪 Experimental (Untested) |

> **Experimental Note:** The app has only been physically tested on **HyperOS** and **One UI** devices so far. Ultra/Extreme mode automation on other Android skins is unverified (though **Standard Battery Saver** works via standard Android `low_power` when `WRITE_SECURE_SETTINGS` is granted via ADB).

---

### ⚙️ Setup & ADB Permissions

You can grant **Usage Access** and **Accessibility** directly inside the app. For one-tap/automatic Standard Battery Saver toggling and automatic Accessibility recovery on HyperOS, these ADB grants are recommended:

```bash
adb shell pm grant com.hann.autoultrasaver android.permission.WRITE_SECURE_SETTINGS
adb shell appops set com.hann.autoultrasaver GET_USAGE_STATS allow
adb shell appops set com.hann.autoultrasaver SCHEDULE_EXACT_ALARM allow
adb shell appops set com.hann.autoultrasaver SYSTEM_ALERT_WINDOW allow
adb shell appops set com.hann.autoultrasaver ACCESS_RESTRICTED_SETTINGS allow
```

---

### 🛠️ Build & Test

```bash
# Run unit tests
./gradlew testDebugUnitTest

# Run lint and build Release APK
./gradlew lintDebug assembleRelease
```

---
---

## 🇹🇷 Türkçe

**Günlük ekran sürenize veya pil seviyenize göre telefonunuzu otomatik olarak Ultra / Maksimum veya Normal Pil Tasarrufu moduna geçiren akıllı Android otomasyon uygulaması.**

### ⬇️ İndirme (APK)

Doğrudan kurulum için en güncel imzalı APK dosyasını **[GitHub Releases](https://github.com/hannxpark000/AutoUltraSaver/releases/latest)** sayfasından indirebilirsiniz.

---

### ✨ Öne Çıkan Özellikler

- **Gerçek Dijital Denge Doğruluğu (`UsageEvents`)**: Launcher, sistem arayüzü ve AOD paketlerini hariç tutarak günlük ekran süresini, kilit açma sayısını, ortalama oturum süresini, haftalık tempo farkını, şarjda kullanım süresini, 4 saatlik dağılımı ve 7/30 günlük uygulama & aylık özetleri hesaplar.
- **Limit Aşımında Görsel Uyarı & Kademeli Koruma**: Günlük hedef süre aşıldığında sayaç halkası kırmızıya döner ve temaya uyumlu geri sayım ekranı (5 / 10 / 30 sn, özel mesaj destekli) açılır. **Ultra / Maksimum Mod**, **Normal Tasarruf** ve **Kademeli Mod** (önce Normal Tasarruf, +15 dk sonra Ultra) desteklenir.
- **Uygulama / Grup Limitleri & Odak Kilidi**: Uygulama bazlı günlük kotalar, ortak **Uygulama Grubu Limitleri** (Sosyal Medya, Oyunlar vb.), **+30 dk Bugün** hızlı uzatma, **Artan Süreyi Devretme** (max +60 dk) ve erteleme/limit artışını koruyan **Odak Kilidi** (Matematik veya 4 haneli PIN).
- **Pil Seviyesine Göre Otomasyon & Şarj Koruma**:
  - Belirlenen pil yüzdesinin (%15–%30) altında otomatik **Normal Pil Tasarrufu**, kritik seviyede (%5–%20) otomatik **Ultra / Maksimum Mod**.
  - **Şarj Koruma Uyarısı** (%80 / %85 / %90 dolunca tek seferlik bildirim), şarja takılınca Normal Tasarruf'u kapatma ve çıkarılınca anında yeniden değerlendirme.
- **Akıllı Koşullar & Bağlam Kuralları**:
  - Şarjdayken, arama/kamera/navigasyon açıkken, **Araç Modu** aktifken ve Bluetooth ses cihazı bağlıyken (**özel cihaz filtreli**) geçişi bekletme.
  - Sıcaklık koruması (42°C+), saat aralığı kuralı, **Öğle / Mola İstisna Penceresi**, **Gece Boşta Kalma Koruması**, **Wi-Fi SSID Otomatik Profili**, **Otomatik Rahatsız Etme (DND)**, hafta sonu limiti, tatil/dondurma modu ve istisna uygulamalar.
  - Seçilen saatte (`00:00` / `02:00` / `04:00` / `06:00`) normal moda otomatik geri dönüş ve günlük sıfırlama.
- **Minimum Pil Tüketimi**: Ekran kapalıyken periyodik alarmlar durur; ekran açıkken kalan süreye göre uyarlanabilir (5 dk → 2 dk → 1 dk) Doze dostu zamanlama kullanır.
- **Modern Arayüz, Widget'lar & Ekstralar**:
  - **Alt Gezinme Çubuğu**, aranabilir akordeon kategori kartları, Material 3, **Material You Dinamik Renk** (Android 12+), **AMOLED Tam Siyah**, Dairesel/Çizgisel sayaç ve **Hızlı Odak / Pomodoro Sayacı** (25 / 45 dk).
  - **4x2 ve 2x1 Mini Widget** (Zümrüt / AMOLED / Cam temaları, opsiyonel bitiş saati), **Oto Ultra** ve **Dondur** Kontrol Merkezi kutucukları, **Özel Profiller**, **Koşul Simülatörü**, **JSON yedek & haftalık otomatik klasör yedeği**, **CSV rapor & PNG görsel paylaşımı**, **İşlem Geçmişi dışa aktarma**, **Türkçe / İngilizce** arayüz, **uygulama içi GitHub güncelleme** ve **Hata / İstek Bildirimi**.

---

### 🌍 Desteklenen Arayüzler

| Marka / Arayüz | Ultra / Maksimum Mod | Normal Pil Tasarrufu | Durum |
|---|---|---|---|
| **Xiaomi / Redmi / POCO (HyperOS / MIUI)** | `com.miui.powercenter.SUPERPOWER_SAVE` + Erişilebilirlik | `low_power` | ✅ Test Edildi |
| **Samsung (One UI)** | `BATTERY_SAVER_SETTINGS` + Maksimum Güç Tasarrufu | `low_power` | ✅ Test Edildi |
| **Diğer Android Cihazlar** *(OPPO, OnePlus, Realme, Huawei, Honor, Pixel/AOSP)* | Deneysel ekran/anahtar eşleştirmesi | `low_power` | 🧪 Deneysel (Test Edilmedi) |

> **Deneysel Notu:** Uygulama şu ana kadar yalnızca **HyperOS** ve **One UI** cihazlarda fiziksel olarak test edilmiştir. Diğer Android arayüzlerinde Ultra/Ekstrem pil tasarrufu otomasyonunun çalışıp çalışmadığı doğrulanmamıştır (ancak ADB `WRITE_SECURE_SETTINGS` izniyle **Normal Pil Tasarrufu** standart Android ayarı üzerinden çalışır).

---

### ⚙️ Kurulum ve İzinler

Uygulama içinden **Ekran Süresi İzni** ve **Erişilebilirlik (Otomatik Geçiş)** izinleri verilebilir. Normal Pil Tasarrufu'nun tek dokunuşla/otomatik açılıp kapanması ve HyperOS'ta erişilebilirlik servisinin otomatik korunması için aşağıdaki ADB izinleri önerilir:

```bash
adb shell pm grant com.hann.autoultrasaver android.permission.WRITE_SECURE_SETTINGS
adb shell appops set com.hann.autoultrasaver GET_USAGE_STATS allow
adb shell appops set com.hann.autoultrasaver SCHEDULE_EXACT_ALARM allow
adb shell appops set com.hann.autoultrasaver SYSTEM_ALERT_WINDOW allow
adb shell appops set com.hann.autoultrasaver ACCESS_RESTRICTED_SETTINGS allow
```

---

### 🛠️ Derleme ve Test

```bash
# Birim testlerini çalıştır
./gradlew testDebugUnitTest

# Lint ve Release APK oluştur
./gradlew lintDebug assembleRelease
```

---

## 👥 Contributors / Katkıda Bulunanlar

- **[HAИN (`@hannxpark000`)](https://github.com/hannxpark000)** — Creator, product direction & testing / Geliştirici, ürün tasarımı ve test
- **Google Gemini** — AI pair programming, code audit & optimization / Yapay zeka destekli geliştirme, kod denetimi ve optimizasyon

---

## 📄 License / Lisans

Developed for personal use and the open-source community. / Kişisel kullanım ve açık kaynak topluluğu için geliştirilmiştir.
