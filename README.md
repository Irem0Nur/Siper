# Siper — Sprint 1 increment

Siper, Turkcell müşterilerini telefon ve SMS dolandırıcılığına karşı koruyan bir hizmettir.
Bu klasör Sprint 1'in çalışan sürümünü içerir (CSE 305, Assignment 3, Option B).

| Klasör | İçerik |
| --- | --- |
| `backend/` | Python (FastAPI) sunucu: abonelik, güvenilir kişiler, SMS sınıflandırıcı, link kontrolü, arayan numara kontrolü |
| `android/` | Kotlin (Jetpack Compose) Android uygulaması |

## Sprint 1'de yapılan user story'ler

| Story | Nerede | Kabul kriteri nasıl sağlanıyor |
| --- | --- | --- |
| US-01 Telefon numarasıyla abone olma | `backend/siper/main.py` (`/auth/*`), `ui/OnboardingScreens.kt` | 6 haneli doğrulama kodu (5 dk geçerli, en fazla 5 deneme). Abonelik tarihi kaydedilir. |
| US-02 Güvenilir kişiler (1–3) | `/contacts`, `/setup/complete`, `ui/ContactsScreen.kt` | 4. kişi eklenemez; kişi eklenmeden kurulum tamamlanamaz; son kişi silinemez. |
| US-05 Gelen SMS tarama | `siper/classifier.py`, `sms/SmsReceiver.kt` | Türkçe metin sınıflandırıcı (TF-IDF + logistic regression) ve dolandırıcılık kalıpları; riskli SMS'te kırmızı bildirim. |
| US-06 SMS'teki linkleri kontrol etme | `siper/links.py`, `ui/HomeScreen.kt` | Linkler oltalama listesiyle ve uyarı işaretleriyle kontrol edilir; tehlikeli link açılmadan önce uyarı penceresi çıkar. |
| US-07 Arayan numara kontrolü | `/callers/check`, `call/SiperCallScreeningService.kt` | Şikayetli veya taklit (spoof) numaralar için gelen arama sırasında uyarı bildirimi. |

## 1. Sunucuyu çalıştırma

Python 3.11 veya üstü gerekir.

```bash
cd backend
python -m venv .venv
# Windows:      .venv\Scripts\activate
# macOS/Linux:  source .venv/bin/activate
pip install -r requirements.txt

# Sınıflandırıcıyı eğit: kendi örneklerimiz + TurkishSMSCollection (4.751 SMS)
python train_model.py --download

# (İsteğe bağlı) USOM'un gerçek zararlı adres listesini indir
python scripts/update_phishing_list.py

# Testleri çalıştır (42 test)
python -m pytest

# Sunucuyu başlat
uvicorn siper.main:app --host 0.0.0.0 --port 8000
```

Sunucunun çalıştığını görmek için tarayıcıda `http://localhost:8000/health` açın.
Tüm uç noktaların listesi ve denemesi için `http://localhost:8000/docs` sayfasını açın.

`train_model.py --download` veri setini indiremezse dosyayı
[buradan](https://huggingface.co/spaces/NimaKL/spamd/resolve/main/TurkishSMSCollection.csv) indirip
`python train_model.py --public-csv TurkishSMSCollection.csv` ile verin. Betik, hangi etiketin
spam olduğunu ekrana yazar; yanlışsa `--spam-label` ile düzeltin.

## 2. Android uygulamasını çalıştırma

1. Android Studio'yu (Ladybug 2024.2 veya daha yeni) açın, **Open** ile `android` klasörünü seçin.
2. Gradle senkronizasyonunun bitmesini bekleyin (ilk seferde birkaç dakika sürer).
3. **Device Manager**'dan Android 14 (API 34) bir emülatör oluşturun ve **Run ▶** ile uygulamayı çalıştırın.
4. Uygulama varsayılan olarak `http://10.0.2.2:8000` adresine bağlanır; bu, emülatörün içinden
   bilgisayarınızdaki sunucunun adresidir. Sağ üstteki ⚙ ile değiştirebilirsiniz.

**Gerçek telefonda:** telefon ve bilgisayar aynı Wi-Fi'da olmalı. ⚙ ayarına bilgisayarın yerel IP'sini
yazın (Windows'ta `ipconfig` → IPv4, örneğin `http://192.168.1.20:8000`). Windows Güvenlik Duvarı
8000 numaralı porta izin vermelidir.

## 3. Demo senaryosu (sprint review için)

1. **Abone ol (US-01):** numara olarak `0532 111 22 33`, ad olarak kendi adınızı girin. Geliştirme
   modunda kod ekranda gösterilir; kodu girip abone olun.
2. **Güvenilir kişi (US-02):** kişi eklemeden "Kurulumu tamamla" pasiftir. 1–3 kişi ekleyin; 4.
   kişi eklenemez. Kurulumu tamamlayın.
3. **İzinler:** ana ekranda "SMS ve bildirim izni ver" ve "Siper'i arama kontrol uygulaması yap"
   butonlarına basın. Kart yeşile döner.
4. **SMS (US-05, US-06):** emülatörün yanındaki **⋯ → Phone → SMS** bölümünden şu mesajı gönderin:
   `Kargonuz teslim edilemedi, adresinizi guncelleyin: ptt-kargo-teslimat.info/odeme`
   Kırmızı bildirim gelir. Bildirime dokunun, linke basın; link açılmadan önce uyarı çıkar.
   Normal bir mesaj (`Aksam yemege geliyorum`) uyarı vermez ama listede yeşil görünür.
5. **Arama (US-07):** **⋯ → Phone → Call device** ile `+905550000001` numarasından arayın.
   Gelen arama ekranında "4 dolandırıcılık şikayeti" uyarısı çıkar. `+905550000100` (doğrulanmış
   kurum) uyarı vermez.

Örnek veriler (`backend/data/callers_seed.csv`, `phishing_domains.txt`) test için uydurulmuş kayıtlardır.

## Bilinen sınırlar (retrospective için)

- **SMS ile kod gönderimi yok.** Gerçek SMS için bir operatör SMS servisi gerekir. Geliştirme modunda
  kod uygulamada gösterilir (`SIPER_DEV_MODE=0` ile kapanır).
- **Turkcell müşterisi olduğu doğrulanmıyor;** her Türkiye cep numarası abone olabiliyor. Bunun için
  operatör entegrasyonu gerekir.
- **Sınıflandırıcı BERTurk değil, TF-IDF + logistic regression.** Hızlı eğitilir ve açıklanabilir;
  BERTurk'e geçiş sonraki sprintte yapılabilir.
- **Başka uygulamadaki linkler engellenemiyor.** Android, varsayılan SMS uygulamasındaki bir linke
  dokunulmasını başka uygulamaya bildirmez. Siper bildirimle uyarır; link uyarısı Siper'in kendi
  ekranında çalışır.
- **Sunucu bağlantısı HTTP.** Yayına almadan önce HTTPS gerekir.
