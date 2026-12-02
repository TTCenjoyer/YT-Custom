# MyTube Video — bez startowego logo M (test)

Ta aktualizacja wyłącza animację ładowania z logo Morphe przy uruchamianiu MyTube Video. Jeśli wcześniej zapisano jeden ze stylów z logo M, aplikacja ustawia styl startowy na „Wyłączony”. Pozostałe style animacji startowej pozostają dostępne.

APK bazuje na kandydacie z listą dozwolonych kanałów Shorts (`shorts-channels-candidate-2026-11-29`). Zachowuje pozostałe poprawki, pakiet `app.morphe.android.youtube`, wersję YouTube 21.47.483 i dotychczasowy podpis. MyTube Music nie jest objęte tym wydaniem.

Sprawdzono, że poza podpisem zmienił się tylko `classes12.dex`. Przeszły `apksigner verify`, `zipalign -c` oraz instalacja przez `adb install -r` na moto e40. Po teście przywrócono wcześniej zainstalowany APK. Ekran USB Lab jest przypięty, więc wyglądu startu nie sprawdzono na otwartej aplikacji. Kandydat Shorts nadal wymaga testu kanałów na telefonie użytkownika.

Zmiana w kodzie poprawek: `patch-prototypes/no-m-splash.diff`. Pliki APK i klucz podpisujący nie są częścią źródeł Git.
