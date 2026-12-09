<div align="center">

# 🔋 Oto Ultra Tasarruf (AutoUltraSaver)

**Günlük ekran sürenize veya pil seviyenize göre telefonunuzu otomatik olarak Ultra / Normal Pil Tasarrufu moduna geçiren akıllı Android otomasyon uygulaması.**

![Platform](https://img.shields.io/badge/Platform-Android-3DDC84?style=for-the-badge&logo=android&logoColor=white)
![Language](https://img.shields.io/badge/Kotlin-2.x-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)
![UI](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white)
![MinSDK](https://img.shields.io/badge/Min%20SDK-29%20(Android%2010)-059669?style=for-the-badge)
![TargetSDK](https://img.shields.io/badge/Target%20SDK-36-064E3B?style=for-the-badge)

[![İndir APK](https://img.shields.io/badge/APK%20%C4%B0ndir-v2.1%20(Releases)-059669?style=for-the-badge&logo=github)](https://github.com/hannxpark000/AutoUltraSaver/releases/latest)

</div>

---

## ⬇️ İndirme (APK)

Doğrudan kurulum için en güncel imzalı APK dosyasını **[GitHub Releases](https://github.com/hannxpark000/AutoUltraSaver/releases/latest)** sayfasından indirebilirsiniz.

---

## 📱 Ekran Görüntüleri

<p align="center">
  <table>
    <tr>
      <td align="center"><b>Ana Sayfa &amp; Dairesel Sayaç</b></td>
      <td align="center"><b>Uygulama Kullanımı &amp; 7 Günlük Grafik</b></td>
      <td align="center"><b>Sol Çekmece Menü</b></td>
    </tr>
    <tr>
      <td><img src="docs/screenshots/home_clean.png" width="240" alt="Ana Sayfa"/></td>
      <td><img src="docs/screenshots/stats_clean.png" width="240" alt="İstatistikler"/></td>
      <td><img src="docs/screenshots/drawer_clean.png" width="240" alt="Menü"/></td>
    </tr>
    <tr>
      <td align="center"><b>Pil &amp; Akıllı Koşullar</b></td>
      <td align="center"><b>Zamanlama, Uyarı &amp; Tema</b></td>
      <td align="center"></td>
    </tr>
    <tr>
      <td><img src="docs/screenshots/conditions_clean.png" width="240" alt="Pil ve Koşullar"/></td>
      <td><img src="docs/screenshots/settings_clean.png" width="240" alt="Ayarlar"/></td>
      <td></td>
    </tr>
  </table>
</p>

---

## ✨ Öne Çıkan Özellikler

- **Gerçek Dijital Denge Doğruluğu (`UsageEvents`)**: Launcher, sistem arayüzü ve AOD paketlerini hariç tutarak günlük ekran süresini, kilit açma sayısını, ortalama oturum süresini ve en çok kullanılan uygulamaları hesaplar.
- **Limit Aşımında Görsel Uyarı**: Günlük hedef süre aşıldığında sayaç halkası kırmızıya döner ve yapılandırılabilir (5 / 10 / 30 sn) geri sayım uyarı ekranı açılır.
- **Pil Seviyesine Göre Otomasyon**:
  - Belirlenen pil yüzdesinin (%15–%30) altında otomatik **Normal Pil Tasarrufu**.
  - Kritik pil yüzdesinin (%5–%20) altında otomatik **Ultra Mod**.
  - Şarja takılınca Normal Pil Tasarrufu'nu otomatik kapatma ve şarjdan çıkarılınca limit aşılmışsa anında yeniden değerlendirme.
- **Akıllı Koşullar & Korumalar**:
  - Şarjdayken bekletme, arama/kamera/navigasyon sırasında erteleme, Bluetooth ses cihazı bağlıyken erteleme.
  - Sıcaklık koruması (42°C+), saat aralığı kuralı, hafta sonu farklı hedef, tatil/dondurma modu ve istisna uygulama listesi.
  - Seçilen saatte (`00:00` / `02:00` / `04:00` / `06:00`) normal moda otomatik geri dönüş ve günlük sıfırlama.
- **Minimum Pil Tüketimi**: Ekran kapalıyken arka plan alarmları durur; ekran açıkken kalan süreye göre uyarlanabilir (5 dk → 2 dk → 1 dk) Doze dostu zamanlama kullanır.
- **Modern Arayüz & Ekstralar**:
  - Material 3, Sistem/Açık/Koyu tema, AMOLED Tam Siyah desteği, 4 vurgu rengi, Dairesel veya Çizgisel sayaç.
  - Ana ekran **Widget'ı**, Kontrol Merkezi **Quick Settings Tile**, uygulama kısayolları, **JSON ayar yedeği** ve **7 günlük CSV rapor** dışa aktarma.

---

## 🌍 Desteklenen Arayüzler

| Marka / Arayüz | Ultra / Maksimum Mod | Normal Pil Tasarrufu | Durum |
|---|---|---|---|
| **Xiaomi / Redmi / POCO (HyperOS / MIUI)** | `com.miui.powercenter.SUPERPOWER_SAVE` + Erişilebilirlik | `low_power` | ✅ Test Edildi |
| **Samsung (One UI)** | `BATTERY_SAVER_SETTINGS` + Maksimum Güç Tasarrufu | `low_power` | ✅ Test Edildi |
| **Diğer Android Cihazlar** *(OPPO, OnePlus, Realme, Huawei, Honor, Pixel/AOSP)* | Deneysel ekran/anahtar eşleştirmesi | `low_power` | 🧪 Deneysel (Test Edilmedi) |

> **Deneysel Notu:** Uygulama şu ana kadar yalnızca **HyperOS** ve **One UI** cihazlarda fiziksel olarak test edilmiştir. Diğer Android arayüzlerinde Ultra/Ekstrem pil tasarrufu otomasyonunun çalışıp çalışmadığı doğrulanmamıştır (ancak ADB `WRITE_SECURE_SETTINGS` izniyle **Normal Pil Tasarrufu** standart Android ayarı üzerinden çalışır).

---

## ⚙️ Kurulum ve İzinler

Uygulama içinden **Ekran Süresi İzni** ve **Erişilebilirlik (Otomatik Geçiş)** izinleri verilebilir. Normal Pil Tasarrufu'nun tek dokunuşla/otomatik açılıp kapanması ve HyperOS'ta erişilebilirlik servisinin otomatik korunması için aşağıdaki ADB izinleri önerilir:

```bash
adb shell pm grant com.hann.autoultrasaver android.permission.WRITE_SECURE_SETTINGS
adb shell appops set com.hann.autoultrasaver GET_USAGE_STATS allow
adb shell appops set com.hann.autoultrasaver SCHEDULE_EXACT_ALARM allow
adb shell appops set com.hann.autoultrasaver SYSTEM_ALERT_WINDOW allow
adb shell appops set com.hann.autoultrasaver ACCESS_RESTRICTED_SETTINGS allow
```

---

## 🛠️ Derleme ve Test

```bash
# Birim testlerini çalıştır
./gradlew testDebugUnitTest

# Lint ve Release APK oluştur
./gradlew lintDebug assembleRelease
```

---

## 📄 Lisans

Bu proje kişisel kullanım ve açık kaynak topluluğu için geliştirilmiştir.
