# Snake Live (TikTok canlı yayın yılanı)

Kendi kendine oynayan, **asla ölmeyen** Snake oyunu. Her tur 200 önceden üretilmiş rotadan biri
rastgele seçilir; yılan tahtayı (12x12) tamamen doldurur ve yeni tur başlar. TikTok canlı yayın
olayları (hediye / beğeni / yorum) sadece **hızı** ve görsel efektleri etkiler, rotayı değiştirmez.

- Paket: `com.snakelive.tiktok` · minSdk 24 · targetSdk 34
- Kotlin + Jetpack Compose (Canvas)

## Nasıl çalışıyor (kısaca)
Açılışta bir kez: 6x6 iri ızgarada rastgele kapsayan ağaç → ağacın etrafı dolaşılarak 12x12'de
**Hamilton halkası** → 200 farklı halka → her biri tam simülasyonla doğrulanır (`RouteValidator`).
Çalışma zamanında A*/BFS/AI yoktur; yılan sadece rotadaki sıradaki hücreye gider. Halka her hücreyi
bir kez gezdiği için gövde ne kadar uzarsa uzasın çarpışma olmaz.

## Gereksinimler
Android Studio Ladybug (2024.2.1) veya üstü, JDK 17.

## APK derleme
1. **Android Studio:** File > Open > proje klasörü → Gradle sync → Build > Build Bundle(s) / APK(s) > Build APK(s).
2. **Terminal:** `./gradlew assembleDebug` → `app/build/outputs/apk/debug/app-debug.apk`
   (Windows: `gradlew.bat assembleDebug`)
3. **GitHub Actions:** projeyi GitHub'a push et → **Actions** sekmesi → son çalışma → **Artifacts** → `SnakeLive-apk`.
4. **Release linki:** `git tag v1.0 && git push origin v1.0` → workflow APK'yı
   `https://github.com/<kullanici>/<repo>/releases` altına `SnakeLive.apk` olarak ekler.

## Telefona kurma
1. APK'yı telefona aktar (USB, Drive, GitHub Release linki).
2. Dosyaya dokun → "Bilinmeyen kaynaklardan yüklemeye izin ver" (Ayarlar > Güvenlik / Uygulama yükleme) → Kur.
   (APK debug anahtarıyla imzalıdır; Play Store için değildir.)

## OBS'e bağlama
- **Kablolu (önerilen):** telefonda Geliştirici seçenekleri > USB hata ayıklama aç. PC'de
  [scrcpy](https://github.com/Genymobile/scrcpy) kur, `scrcpy` komutunu çalıştır. OBS'te
  **Kaynak Ekle > Pencere Yakalama** (scrcpy penceresi) → kırp/ölçekle.
- **Kablosuz:** `adb tcpip 5555`, `adb connect <telefon-ip>:5555`, sonra `scrcpy`. Veya Windows'ta "Bağlan" (Miracast) ile yansıt.

## TikTok canlı yayın olaylarını bağlama (TikFinity)
Uygulama, PC'deki **TikFinity** masaüstü uygulamasının yerel WebSocket'ine bağlanır.
1. PC ve telefon **aynı Wi-Fi**'de olsun. TikFinity'yi aç, TikTok hesabına bağla.
2. PC'nin yerel IP'sini bul (Windows: `ipconfig`). Gerekirse güvenlik duvarında **21213** portuna izin ver.
3. Uygulamada sağ alttaki bağlantı göstergesine dokun → `ws://<PC-IP>:21213/` yaz → Kaydet.
4. Gösterge yeşile ("TikFinity bağlı") dönmeli. Bağlantı yoksa oyun normal hızda çalışır ("bağlantı yok").

Olaylar: `gift` → 3 sn %50 hız · `like` → parıltı · yorumda `hızlan` / `yavaşla` / `normal` → hız değişir.
> Not: TikFinity'nin yerel WebSocket adresi/mesaj biçimi sürüme göre değişebilir. Beklenen biçim
> `{"event":"gift|like|chat","data":{"comment":"..."}}`. Farklıysa `tiktok/TikTokBridge.kt` içindeki `handle()` fonksiyonunu uyarla.

## TikTok'ta yayın başlatma
1. Telefonda uygulamayı aç, PC'de scrcpy + OBS sahnesini hazırla.
2. TikTok'ta canlı yayını PC'den **TikTok LIVE Studio** ile (OBS çıkışını kaynak alarak) başlat
   (canlı yayın erişimi için TikTok'un hesap şartları geçerlidir).
3. Yayın sırasında telefonun ekranı açık kalır (uygulama bunu otomatik ister).

## İzinler ve gizlilik
- `INTERNET`, `ACCESS_NETWORK_STATE`: yalnızca TikFinity'ye (yerel ağ) bağlanmak için.
- Uygulama kişisel veri toplamaz, hiçbir yere göndermez. Yorum metni sadece "hızlan/yavaşla" kontrolü için bellekte işlenir.
- `usesCleartextTraffic=true`: yerel `ws://` bağlantısı için gerekir.

## Ayarlar
`game/GameConfig.kt`: `BOARD_SIZE` (çift olmalı), `SPEED_MS`, `ROUTE_COUNT`, `FOOD_START_INDEX`, `FOOD_INTERVAL`.
