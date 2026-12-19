# FrameGuide

Minecraft Java 26.2'de bir eşya arayıp onu gösteren en yakın çerçeveye gidebilirsin. Arayüz oyun diline göre Türkçe veya İngilizce açılır. İki dildeki eşya adlarıyla da arama yapabilirsin.

[Son sürümü indir](https://github.com/vacb1r/FrameGuide/releases/latest) · [Kurulum ve sunucu ayarları](KURULUM.txt)

![Ruh Kumu araması ve klavye seçimi](docs/search.png)

## Kurulum

1. Fabric 26.2 profilinin `mods` klasörüne oyun sürümüne uygun Fabric API'yi ve `FrameGuide-Fabric-2.5.0.jar` dosyasını ekle. Eski FrameGuide modunu kaldır.
2. Uzaktaki depoları da aramak için Paper sunucusunun `plugins` klasörüne `FrameGuide-Paper-2.0.0.jar` dosyasını ekleyip sunucuyu yeniden başlat. Paper 2.0.0 zaten kuruluysa değiştirmene gerek yok.

| Kontrol | İşlev |
| --- | --- |
| Y | Aramayı aç ve doğrudan yazmaya başla |
| ← ↑ ↓ → | Vurgulanan eşyayı değiştir |
| Fare tekeri veya kaydırma çubuğu | Sonuçları kaydır |
| Enter veya sol tık | Mesafesi görünen eşyaya yönlendirmeyi başlat |
| Shift + Y | Aramayı ve yönlendirmeyi durdur |

Arama, normal ve parlayan eşya çerçevelerini kapsar. Sandıkların içeriği okunmaz. Hedefe 2,5 blok yaklaşınca ok kendiliğinden kapanır. Sunucu eklentisi yalnızca kurulumdan sonra yüklenen bölgelerdeki çerçeveleri kaydeder. Eklenti yoksa arama istemcinin görebildiği çerçevelerle sınırlıdır.

**Paylaşımlı sunucular** için `frameguide.use` iznini gözden geçir. Varsayılan izinle oyuncular aynı dünyadaki diğer depoların çerçevelerini de bulabilir.

Birinci şahısta ok, hedefin nişangâha göre ekranda kaldığı yönü gösterir. Örneğin çerçevenin üstüne bakıyorsan ok aşağı döner. Alttaki **Y +2**, çerçevenin ayağının bulunduğu bloktan iki blok yukarıda olduğunu belirtir. F5 görünümünde ok karakterin üzerinde kalır.

![Nişangâha yaklaşan yön oku](docs/aim.png)

## Güncellemeler

2.5.0 ve sonrasında oyun açılırken GitHub'daki son kararlı sürüm kontrol edilir. 2.4.x kullanıcılarının ilk güncellemeyi elle yapması gerekir. Yeni, imzalı bir Fabric sürümü varsa ana menüde **İndir ve kur** veya **Şimdi değil** seçenekleri çıkar. Kabul edersen indirme tamamlanana kadar bekle. Minecraft'ı tamamen kapatıp yeniden aç. Paper eklentisi ayrı güncellenir.

- Mod, GitHub'a sürüm sorgusu gönderir. Hesap veya erişim anahtarı gerekmez. Kontrolü kapatmak için oyun klasöründe `config/frameguide-disable-updates` adlı boş bir dosya oluştur.
- İndirilen JAR'ın SHA-256 özeti, yayıncı imzası, mod kimliği, sürümü ve Minecraft 26.2 uyumluluğu kontrol edilir. Kurulum yalnızca doğrudan `mods` klasöründeki tekil JAR için desteklenir.
- Çıkışta kısa süreli bir Java işlemi oyun dosyayı bırakana kadar bekler. Önceki JAR `.frameguide/previous.jar.bak` konumunda, kurulum günlüğü `.frameguide/install.log` içindedir. Geri dönmek için oyun kapalıyken yeni JAR'ı çıkarıp yedeğin bir kopyasını `mods/FrameGuide-Fabric.jar` olarak yerleştir.

## English

Install Fabric API for Minecraft 26.2 and the Fabric JAR in your client's `mods` folder. The optional Paper plugin indexes frames in chunks loaded since installation. Place its JAR in the server's `plugins` folder and restart Paper. Review the `frameguide.use` permission on shared servers.

Press **Y** and type an English or Turkish item name. The best match is highlighted. Scroll or use the arrow keys, then press **Enter** or click a result with a distance. Navigation ends within 2.5 blocks of the frame. Press **Shift + Y** to stop early.

Starting with 2.5.0, FrameGuide checks GitHub Releases on startup and asks before downloading a newer signed Fabric JAR. Select **Download & install**, wait for verification and quit the game completely. A short-lived Java installer backs up the previous file in `.frameguide/previous.jar.bak` and replaces it after exit. Restart to play. Create `config/frameguide-disable-updates` to disable checks. Earlier versions require one manual update. Paper is updated separately.

## Build

Use JDK 25 and Gradle 9.9.3 from the repository root. Each subdirectory is an independent Gradle project.

```sh
gradle -p Mod build
gradle -p FrameGuide build
```

The Fabric build runs `checkGrid`, `checkDirection` and `checkUpdates`. The client JAR is in `Mod/build/libs/`. The server JAR is in `FrameGuide/build/libs/` and is renamed to `FrameGuide-Paper-2.0.0.jar` for distribution.

## Publishing a compatible update

1. Set the new stable version in `Mod/build.gradle` and `Mod/src/main/resources/fabric.mod.json`, update the docs, then run the build and test in Minecraft.
2. On the publisher's Windows profile, run `./tools/Sign-FrameGuide.ps1 Mod/build/libs/FrameGuide-Fabric-X.Y.Z.jar` in PowerShell 7. The script uses the local DPAPI-protected P-256 key. Keep a secure recovery copy of the signing key. Never commit it.
3. Push the source and a matching `vX.Y.Z` tag. Attach both `FrameGuide-Fabric-X.Y.Z.jar` and `FrameGuide-Fabric-X.Y.Z.jar.sig` to that tag's public GitHub Release. Publish it as the latest stable release. A commit, draft, prerelease or unsigned JAR alone does not trigger an update.

The updater is tied to this repository and Minecraft 26.2. Forks should change the repository and verification key or disable the updater.
