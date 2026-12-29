# Aidat Takip — iOS, iPadOS ve macOS (SwiftUI)

Bu klasör, **Aidat Takip** uygulamasının **iPhone (iOS 17+)**, **iPad (iPadOS 17+)** ve **Mac (macOS 14+)** için tek kod tabanıyla yazılmış yerel SwiftUI kaynak kodlarını içerir.

## Xcode ile Nasıl Çalıştırılır?

1. Projeyi AI Studio'dan **ZIP** olarak indirin veya **GitHub**'a aktarın.
2. Mac bilgisayarınızda **Xcode 15+** açın → **File → New → Project → Multiplatform → App** seçin:
   - **Product Name:** `AidatTakip`
   - **Interface:** `SwiftUI`
   - **Language:** `Swift`
3. Oluşan projedeki varsayılan `ContentView.swift` ve `AidatTakipApp.swift` dosyalarını silin, `/ios/AidatTakip/` altındaki tüm `.swift` dosyalarını (ve `Views/` klasörünü) Xcode projenize sürükleyip bırakın (**Copy items if needed** seçeneği işaretli olsun).
4. Hedef olarak **iPhone**, **iPad** veya **My Mac** seçip **Run (⌘R)** tuşuna basın.

## Ortak Veri Uyumluluğu

- **Ayar & Yedek → JSON Yedeği İndir / Geri Yükle** dosyası Android, iOS, macOS ve Web sürümleri arasında %100 uyumludur.
