# YT-Custom

Dwie osobne aplikacje na Androida 8 lub nowszego, zbudowane ze wspólnego kodu.

- **MyTube** odtwarza filmy i dźwięk.
- **MyTube Music** korzysta z wyszukiwania utworów YouTube Music i odtwarzania audio.

Od wersji 0.2.2 aplikacje nazywają się MyTube i MyTube Music oraz mają czerwone ikony odtwarzania. Zapamiętują połączenie konta i automatycznie odnawiają wcześniej udzielony dostęp Google przy uruchomieniu. Odłącz konto wyłącza automatykę. Ponowne potwierdzenie jest potrzebne, jeśli Google wymaga interakcji. Pakiety i podpis pozostają zgodne z poprzednimi wersjami. Nazwy plików APK zachowują dotychczasowe prefiksy, aby działał aktualizator starszych instalacji.

## Pierwsze uruchomienie

Od wersji 0.2.5 obie aplikacje zaczynają bez presetowych zainteresowań. W MyTube można wybrać kanały z subskrypcji YouTube, wpisać własne zainteresowania albo pominąć konfigurację. MyTube Music ma osobne zainteresowania i nie pobiera ich z subskrypcji zwykłego YouTube; można je wpisać lub zaimportować historię muzyczną. Pominięcie zapisuje pustą listę i nie blokuje wyszukiwania. Wybór jest zapamiętywany osobno dla obu aplikacji.

Od 0.2.7 można też w pierwszym ekranie lub w ustawieniach zaimportować historię oglądania z [Google Takeout](https://takeout.google.com/). W eksporcie YouTube i YouTube Music ustaw format historii na JSON, a następnie wskaż ZIP albo `watch-history.json`. Aplikacja zachowuje najwyżej 300 ostatnich różnych filmów i nadaje pierwszeństwo często oglądanym kanałom. Dane są czytane na telefonie; archiwum nie jest przesyłane do autora aplikacji. Eksport może zawierać prywatne dane, więc nie dodawaj go do publicznego repo. Nie jest to kopia wewnętrznego algorytmu YouTube ani ciągła synchronizacja.

Od 0.2.8 import rozdziela zdarzenia YouTube i YouTube Music według źródła w eksporcie. Jeśli wcześniejsze MyTube Music dostało zainteresowania z subskrypcji zwykłego YouTube, rozpoznany zestaw zostaje usunięty i pojawia się ponowny wybór.

Wydanie 0.2.10 zawiera jednorazowy profil poleceń wywnioskowany ze zrzutów głównej użytkownika. MyTube wyszukuje między innymi historię, popularnonaukowe filmy, Surviving Mars, musical Hamilton i wywiady; MyTube Music wyszukuje musicale, ich ścieżki dźwiękowe i muzykę klasyczną. Po aktualizacji istniejącej instalacji profil jest dodawany raz, z zachowaniem wcześniejszych zainteresowań. Przy czystej instalacji można go wybrać na pierwszym ekranie. Przycisk w ustawieniach pozwala go ponownie wczytać. Są to lokalne hasła wyszukiwania i priorytety, a nie import spersonalizowanego modelu ani strony głównej YouTube.

## Playlisty

W wyszukiwarce każdej aplikacji wybierz **Playlisty**, aby znaleźć publiczną listę po nazwie, albo wklej link `youtube.com/playlist?list=…` lub `watch?v=…&list=…`. Kliknięcie wyniku uruchamia nagrania po kolei. Playlisty konta są w Bibliotece po połączeniu Google; kliknięcie nagrania w takiej playliście odtwarza też następne pozycje. Kolejka dobiera kolejne nagrania w tle, a w MyTube pod filmem widać następną część listy. Publiczny ekstraktor nadal nie odtwarza prywatnych filmów.

Przy aktualizacji stare, niezmienione zestawy domyślne są usuwane i pojawia się ekran wyboru. Własne zapisane zainteresowania są zachowywane. Tematy można później zmienić w ustawieniach.

## Funkcje

- Tryb ciemny domyślnie włączony w obu aplikacjach. Przełącznik **Ustawienia → Wygląd → Tryb ciemny** działa od razu, a wybór jest zapamiętywany osobno dla Video i Music.

- Natywny odtwarzacz Media3 z usługą odtwarzania w tle, sterowaniem na ekranie blokady i obsługą słuchawek.
- Bez reklamowego odtwarzacza YouTube. Publiczne strumienie pobiera NewPipe Extractor. Żądania do znanych domen reklamowych są blokowane.
- Lokalne polecenia oparte na zainteresowaniach, priorytetach kanałów i historii. Lista ogranicza powtarzanie tego samego kanału.
- Tryb jednorazowy pomija historię i uczenie dla nowych odtworzeń. Przycisk w odtwarzaczu pozwala wykluczyć również bieżące nagranie.
- Zapisane nagrania, kolejka i opcjonalne automatyczne odtwarzanie podobnego nagrania.
- Czarno-białe miniatury oraz Shorts tylko od wybranych kanałów.
- Filtrowanie oznaczonych treści AI. Przy mniej niż 100 000 wyświetleń kanał może być automatycznie wyłączany z lokalnych poleceń.

Ustawienia, zapisane nagrania i historia są osobne dla obu aplikacji. Publiczne treści działają bez logowania. Opcjonalne połączenie konta Google udostępnia natywne listy subskrypcji i playlist przez oficjalne YouTube Data API. Podstawowe połączenie prosi tylko o odczyt. W MyTube przycisk subskrybowania lub anulowania na ekranie kanału wymaga osobnej zgody Google na zarządzanie kontem YouTube; nie jest ona potrzebna do samego odczytu. Aplikacje nie zmieniają playlist ani historii konta YouTube. Odtwarzanie prywatnych filmów nie jest obsługiwane.

Google nie udostępnia spersonalizowanej strony głównej przez to API. Polecenia działają lokalnie na podstawie ustawień i historii tej aplikacji. Rdzeń rekomendacji, filtrowania i komunikacji z YouTube Data API napisano w **Rust**, a interfejs, zgoda Google i odtwarzanie w tle korzystają z Kotlin i bibliotek Androida.

Konfiguracja Google jest w trybie testowym: logowanie jest dostępne dla dodanych testerów. Szczegóły budowania i rejestracji własnego podpisu opisano w [OAUTH-SETUP.md](OAUTH-SETUP.md). Zasady obsługi danych znajdują się w [PRIVACY.md](PRIVACY.md).

Lokalne blokowanie kanałów dotyczy tych aplikacji. Oznaczenia AI pochodzą z deklaracji twórcy i etykiet YouTube, więc nieoznaczone materiały mogą pozostać widoczne.

Publiczny dostęp do YouTube może być czasowo ograniczany przez serwis. Ekstraktor wymaga aktualizacji, gdy zmienia się sposób dostarczania danych lub strumieni. Sponsorowane fragmenty nagrane wewnątrz filmu pozostają częścią filmu.

## Instalacja

Wersja 0.1.1 zawiera aktualizator GitHub. Sprawdza opublikowane wydania przy uruchomieniu aplikacji oraz co 12 godzin. Automatyczne pobieranie działa w sieci bez limitu danych, np. Wi-Fi. W ustawieniach można wyłączyć automatykę lub ręcznie sprawdzić i pobrać nową wersję.

Po pobraniu pojawia się przycisk **Zainstaluj**. Android może poprosić o zezwolenie na instalowanie aktualizacji przez tę aplikację i o zatwierdzenie instalacji. Wersję 0.1.1 trzeba pierwszy raz zainstalować ręcznie, ponieważ wersja 0.1.0 nie zawiera aktualizatora.

Aktualizator wybiera APK odpowiednie dla klienta filmów lub muzyki. Sprawdza rozmiar, sumę SHA-256 udostępnioną przez GitHub, nazwę pakietu, numer wersji i podpis zgodny z zainstalowaną aplikacją. Obsługuje też wydania testowe z numerem postaci `v0.1.1`. Kolejne wydania muszą mieć zwiększony `versionCode`, nowy numer wersji i ten sam klucz podpisujący.

Zainstaluj odpowiedni plik APK na telefonie i zezwól na instalację z wybranego źródła, gdy Android o to poprosi. Oba pakiety można zainstalować jednocześnie.

Po pierwszym uruchomieniu zmień zainteresowania w ustawieniach. Menu nagrania pozwala zapisać je, dodać do kolejki, nadać priorytet kanałowi albo wyłączyć kanał z poleceń.

## Budowanie

Potrzebne są JDK 17 lub 21, Android SDK 35, Build Tools 35.0.0, Android NDK r27c lub nowszy oraz aktualny Rust stable i Cargo. Ustaw `ANDROID_HOME` na katalog SDK, a `ANDROID_NDK_HOME` na katalog NDK. Cargo musi być w PATH (lub ustaw zmienną `CARGO` na ścieżkę do pliku wykonywalnego). Na Windows potrzebny jest także linker zgodny z wybranym hostem Rust: MSVC Build Tools dla toolchainu MSVC albo linker GNU dla toolchainu GNU.

```sh
rustup target add aarch64-linux-android armv7-linux-androideabi x86_64-linux-android
cargo test --manifest-path rust-core/Cargo.toml --locked
./gradlew assembleVideoDebug assembleMusicDebug
./gradlew testVideoDebugUnitTest testMusicDebugUnitTest
```

APK trafiają do `app/build/outputs/apk/video/debug/` i `app/build/outputs/apk/music/debug/`. Wersje debug służą do instalacji i testowania. Do własnych wydań używaj stałego klucza podpisującego i przechowuj go poza repozytorium.

Opcjonalny test sieciowy uruchamia się po ustawieniu zmiennej `YT_LIVE_TEST=1`. Pobiera publiczne wyniki i sprawdza dostępność strumieni. Wynik zależy od dostępności YouTube dla danego adresu IP.

## Licencje

Kod aplikacji jest udostępniony na GPL-3.0-or-later. Biblioteka [NewPipe Extractor](https://github.com/TeamNewPipe/NewPipeExtractor) jest udostępniona na GPL-3.0-or-later. Odtwarzanie realizuje [AndroidX Media3](https://github.com/androidx/media), udostępnione na Apache-2.0. Pozostałe zależności zachowują własne licencje.
