# Przycisk sprawdzania aktualizacji — test

W bieżących pakietach Video i Music dodano w ustawieniach Morphe pozycję
„Sprawdź aktualizacje”. Video pokazuje ją w kategorii „Ustawienia MyTube”,
Music na początku ustawień. Każda aplikacja czyta swój plik w `updates/` na
gałęzi `patched-original-icons`, porównuje numer kompilacji, a po naciśnięciu
„Pobierz” korzysta z Android DownloadManager. Przed uruchomieniem systemowego
instalatora kontroluje długość i SHA-256 APK, pakiet, numer wersji oraz
certyfikat podpisujący. Android może poprosić użytkownika o jednorazowe
zezwolenie na instalację spoza sklepu i o potwierdzenie każdej aktualizacji.
Nie ma cichej instalacji.

Pierwsze testowe APK mają numer kompilacji aktualizatora `1`. Pliki
`updates/video.json` i `updates/music.json` wskazują już drugie wydanie z
numerem `2`, aby można było przetestować wykrycie i instalację. Po zainstalowaniu
drugiego wydania sprawdzenie powinno pokazać „Nie ma nowszej aktualizacji”.
Przy kolejnym wydaniu należy
zwiększyć numer właściwej aplikacji w `UpdateBridge.java`, opublikować APK
z tym samym pakietem i podpisem, a następnie zaktualizować odpowiedni JSON
o nowy numer, kod wersji, rozmiar, sumę SHA-256 i URL zasobu. Nie podnosić
numeru w JSON przed dostępnością APK. Dla bezpieczeństwa aktualizator
przyjmuje tylko adresy APK z Releases repo `TTCenjoyer/YT-Custom`.

Źródło kodu jest w `patch-prototypes/UpdateBridge.java`. APK bazują na
`video-settings-panel-test-2026-12-02` i `music-song-first-test-2026-12-02`;
ich pozostałe poprawki oraz ikony zostały zachowane. Dodano do manifestów
`REQUEST_INSTALL_PACKAGES` i klasę aktualizatora w odpowiednim DEX.

Sprawdzono kompilację Java/DEX, podpis, pakiety, uprawnienie, zipalign i
instalację obu APK przez `adb install -r` na moto e40. 352 referencje zasobów
Video i 149 Music w manifestach pozostały w tej samej kolejności i pod tymi
samymi identyfikatorami. Ekran moto jest przypięty do USB Lab; zachowanie
przycisku, pobierania i instalatora na otwartym telefonie **nie zostało
jeszcze sprawdzone**. Wydanie jest testowe.

Źródła Git nie zawierają oryginalnych APK, klucza podpisującego ani danych
konta. Kod aplikacji Kotlin/Rust `pl.ttc.spokojny.*` nie jest bazą tych APK.
