# Testowa poprawka kliknięcia ustawień MyTube Video

Użytkownik potwierdził błąd: przycisk z etykietą „Ustawienia MyTube” na
karcie „Ty” nadal otwierał ekran „Odnów subskrypcję Premium”. Zmiana tekstu
nie usuwała natywnej akcji `SPunlimited` w YouTube.

W tej wersji `PremiumSettingsButton` rozpoznaje przycisk również w tekście
rysowanym przez Litho i zapamiętuje jego obszar. `MainActivity.dispatchTouchEvent`
przechwytuje dotknięcie w tym obszarze przed natywną obsługą, otwiera
wewnętrzne ustawienia Morphe/MyTube i nie przekazuje tego dotknięcia do
strony Premium. Dotyczy tylko nagłówka karty „Ty”; pozostałe dotknięcia
przechodzą do YouTube.

Bazą jest Video z `updater-check-flow-test-2026-12-02`; wszystkie dotychczasowe
filtry i przycisk „Sprawdź aktualizacje” pozostają. Numer kompilacji
aktualizatora Video wzrósł z 2 do 3, a `versionCode` z 1561317017 do
1561317018. MyTube Music nie zmieniono. Po publikacji `updates/video.json`
ma wskazywać ten APK; `updates/music.json` nadal wskazuje build 2.

Sprawdzono kompilację Java/DEX i smali, pakiet, certyfikat, `zipalign -c`
oraz `adb install -r` nad poprzednim Video na moto e40. Ekran USB Lab jest
przypięty, więc **rzeczywiste kliknięcie i wynik w interfejsie pozostają do
sprawdzenia na telefonie użytkownika**. To wydanie testowe.

Źródło: `patch-prototypes/PremiumSettingsButton.java` oraz
`patch-prototypes/UpdateBridge.java`; oryginalnego APK i klucza podpisującego
nie ma w repo.
