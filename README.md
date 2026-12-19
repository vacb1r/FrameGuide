# FrameGuide

Minecraft Java 26.2'de bir eşya arayıp onu gösteren en yakın çerçeveye gidebilirsin. Arayüz oyun diline göre Türkçe veya İngilizce açılır. İki dildeki eşya adlarıyla da arama yapabilirsin.

[Son sürümü indir](https://github.com/vacb1r/FrameGuide/releases/latest) · [Kurulum ve sunucu ayarları](KURULUM.txt)

![Ruh Kumu araması ve klavye seçimi](docs/search.png)

## Kurulum

1. Fabric 26.2 profilinin `mods` klasörüne oyun sürümüne uygun Fabric API'yi ve `FrameGuide-Fabric-2.4.0.jar` dosyasını ekle. Eski FrameGuide modunu kaldır.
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

## English

Install Fabric API for Minecraft 26.2 and the Fabric JAR in your client's `mods` folder. The optional Paper plugin indexes frames in chunks loaded since installation. Place its JAR in the server's `plugins` folder and restart Paper. Review the `frameguide.use` permission on shared servers.

Press **Y** and type an English or Turkish item name. The best match is highlighted. Scroll or use the arrow keys, then press **Enter** or click a result with a distance. Navigation ends within 2.5 blocks of the frame. Press **Shift + Y** to stop early.

## Build

Use JDK 25 and Gradle 9.9.3 from the repository root. Each subdirectory is an independent Gradle project.

```sh
gradle -p Mod build
gradle -p FrameGuide build
```

The Fabric build runs `checkGrid` and `checkDirection`. The client JAR is in `Mod/build/libs/`. The server JAR is in `FrameGuide/build/libs/` and is renamed to `FrameGuide-Paper-2.0.0.jar` for distribution.
