# YT-Custom

Dwie osobne aplikacje na Androida 8 lub nowszego, zbudowane ze wspólnego kodu.

- **Spokojny Video** odtwarza filmy i dźwięk.
- **Spokojna Muzyka** korzysta z wyszukiwania utworów YouTube Music i odtwarzania audio.

## Funkcje

- Natywny odtwarzacz Media3 z usługą odtwarzania w tle, sterowaniem na ekranie blokady i obsługą słuchawek.
- Bez reklamowego odtwarzacza YouTube. Publiczne strumienie pobiera NewPipe Extractor. Żądania do znanych domen reklamowych są blokowane.
- Lokalne polecenia oparte na zainteresowaniach, priorytetach kanałów i historii. Lista ogranicza powtarzanie tego samego kanału.
- Tryb jednorazowy pomija historię i uczenie dla nowych odtworzeń. Przycisk w odtwarzaczu pozwala wykluczyć również bieżące nagranie.
- Zapisane nagrania, kolejka i opcjonalne automatyczne odtwarzanie podobnego nagrania.
- Czarno-białe miniatury oraz Shorts tylko od wybranych kanałów.
- Filtrowanie oznaczonych treści AI. Przy mniej niż 100 000 wyświetleń kanał może być automatycznie wyłączany z lokalnych poleceń.

Ustawienia, zapisane nagrania i historia są osobne dla obu aplikacji. Aplikacje korzystają z publicznych treści bez logowania do Google. Lokalne blokowanie kanałów dotyczy tych aplikacji. Oznaczenia AI pochodzą z deklaracji twórcy i etykiet YouTube, więc nieoznaczone materiały mogą pozostać widoczne.

Publiczny dostęp do YouTube może być czasowo ograniczany przez serwis. Ekstraktor wymaga aktualizacji, gdy zmienia się sposób dostarczania danych lub strumieni. Sponsorowane fragmenty nagrane wewnątrz filmu pozostają częścią filmu.

## Instalacja

Wersja 0.1.1 zawiera aktualizator GitHub. Sprawdza opublikowane wydania przy uruchomieniu aplikacji oraz co 12 godzin. Automatyczne pobieranie działa w sieci bez limitu danych, np. Wi-Fi. W ustawieniach można wyłączyć automatykę lub ręcznie sprawdzić i pobrać nową wersję.

Po pobraniu pojawia się przycisk **Zainstaluj**. Android może poprosić o zezwolenie na instalowanie aktualizacji przez tę aplikację i o zatwierdzenie instalacji. Wersję 0.1.1 trzeba pierwszy raz zainstalować ręcznie, ponieważ wersja 0.1.0 nie zawiera aktualizatora.

Aktualizator wybiera APK odpowiednie dla klienta filmów lub muzyki. Sprawdza rozmiar, sumę SHA-256 udostępnioną przez GitHub, nazwę pakietu, numer wersji i podpis zgodny z zainstalowaną aplikacją. Obsługuje też wydania testowe z numerem postaci `v0.1.1`. Kolejne wydania muszą mieć zwiększony `versionCode`, nowy numer wersji i ten sam klucz podpisujący.

Zainstaluj odpowiedni plik APK na telefonie i zezwól na instalację z wybranego źródła, gdy Android o to poprosi. Oba pakiety można zainstalować jednocześnie.

Po pierwszym uruchomieniu zmień zainteresowania w ustawieniach. Menu nagrania pozwala zapisać je, dodać do kolejki, nadać priorytet kanałowi albo wyłączyć kanał z poleceń.

## Budowanie

Potrzebne są JDK 17 lub 21, Android SDK 35 i Build Tools 35.0.0. Ustaw `ANDROID_HOME` na katalog SDK.

```sh
./gradlew assembleVideoDebug assembleMusicDebug
./gradlew testVideoDebugUnitTest testMusicDebugUnitTest
```

APK trafiają do `app/build/outputs/apk/video/debug/` i `app/build/outputs/apk/music/debug/`. Wersje debug służą do instalacji i testowania. Do własnych wydań używaj stałego klucza podpisującego i przechowuj go poza repozytorium.

Opcjonalny test sieciowy uruchamia się po ustawieniu zmiennej `YT_LIVE_TEST=1`. Pobiera publiczne wyniki i sprawdza dostępność strumieni. Wynik zależy od dostępności YouTube dla danego adresu IP.

## Licencje

Kod aplikacji jest udostępniony na GPL-3.0-or-later. Biblioteka [NewPipe Extractor](https://github.com/TeamNewPipe/NewPipeExtractor) jest udostępniona na GPL-3.0-or-later. Odtwarzanie realizuje [AndroidX Media3](https://github.com/androidx/media), udostępnione na Apache-2.0. Pozostałe zależności zachowują własne licencje.
