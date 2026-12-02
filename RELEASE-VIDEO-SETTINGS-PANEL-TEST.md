# MyTube Video — przycisk ustawień na karcie „Ty” (test)

Wersja testowa zamienia przycisk „Przejdź do Premium” w nagłówku karty „Ty” na „Ustawienia MyTube”. Dotknięcie ma otwierać wewnętrzne ustawienia aplikacji. Na początku ustawień są: przełącznik czarno-białych miniatur (z wyjątkiem Historii), skrót do kanałów z dozwolonymi Shorts, filtr kanałów AI i tryb jednorazowego oglądania. Poprawiono też klucz ekranu Shorts, żeby edytor listy kanałów mógł pojawić się w tej sekcji. Odtwarzany film nie jest objęty filtrem miniatur.

APK bazuje na `video-no-m-splash-2026-12-02`. Zachowuje pozostałe poprawki, oryginalną ikonę YouTube, pakiet `app.morphe.android.youtube`, wersję 21.47.483 i podpis. MyTube Music nie jest objęte tym wydaniem. Wyjątki Shorts nadal są eksperymentalnym kandydatem.

SHA-256 APK: `8c7f903a1984cdbf8b54e8330527583673d08cc8627e4e04af8fa78273747e34`.

Sprawdzono kompilację i strukturę DEX, `apksigner verify`, `zipalign -c`, pakiet, wersję, podpis oraz `adb install -r` na moto e40. Po teście przywrócono wcześniej zainstalowany APK i potwierdzono jego SHA-256. Telefon ma przypięty ekran USB Lab, dlatego wyglądu i działania przycisku, ustawień oraz Historii nie sprawdzono w uruchomionej aplikacji. To wydanie służy do ręcznego testu interfejsu.

Źródła zmian znajdują się w `patch-prototypes/`: `PremiumSettingsButton.java`, `MyTubeSettings.java`, `GrayThumbnails.java`, `ShortsAllowlist.java` i `build-video-settings-button.py`. Lokalna integracja dodaje wywołania do `LayoutComponentsFilter.hidePageHeaderButtons`, `MainActivity.onResume` i `YouTubePreferenceFragment.initialize`, a także metodę `LayoutComponentsFilter.isHistoryBrowse`. APK i klucz podpisujący nie są częścią źródeł Git.
