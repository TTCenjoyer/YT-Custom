# Test wykrywania nowszego wydania

Drugie testowe APK dla Video i Music mają ten sam przycisk „Sprawdź
aktualizacje” co wydanie `updater-button-test-2026-12-02`, a ich numer
kompilacji aktualizatora wzrósł z 1 na 2. Androidowy `versionCode` wzrósł
odpowiednio z 1561317016 na 1561317017 (Video) i z 94752240 na 94752241
(Music). Pakiety, ikony, pozostałe poprawki i certyfikat podpisujący są
zachowane.

Po opublikowaniu tych APK pliki `updates/video.json` i
`updates/music.json` wskazują ich URL, rozmiar i SHA-256 z numerem `build=2`.
Użytkownik może więc zainstalować pierwsze testowe APK, nacisnąć w nich
„Sprawdź aktualizacje” i zobaczyć ten nowszy test. Następnie przycisk ma
pobrać odpowiednie APK i otworzyć systemowy instalator. W nowym APK ponowne
sprawdzenie powinno zgłosić brak kolejnej wersji.

Potwierdzono poprawność podpisu, pakiety, numery wersji i instalację obu
APK przez `adb install -r` na moto e40 nad wydaniem z numerem kompilacji 1.
Nie można było otworzyć aplikacji na tym telefonie z powodu przypiętego
ekranu USB Lab. Wykrywanie aktualizacji, pobieranie oraz zatwierdzenie
instalacji **wymagają testu na telefonie użytkownika**.

Źródło i format plików aktualizacji są w `patch-prototypes/UpdateBridge.java`
oraz `updates/`. Nie publikowano oryginalnych APK, klucza ani danych konta.
