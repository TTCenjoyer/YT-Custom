# MyTube Music — domyślny utwór i pozycja przy przełączaniu (test)

Testowa aktualizacja tylko MyTube Music 9.47.52. Zastępuje wcześniejszy APK Music bez zmiany pakietu, wersji ani podpisu.

## Zmiany

- Włącza domyślnie wyszukiwanie i odtwarzanie wersji „Utwór” zamiast teledysku, gdy YouTube Music udostępnia obie wersje. Przełącznik „Automatycznie wybieraj wersję utworu” w ustawieniach Morphe pozwala to wyłączyć. Ręczny wybór wersji „Wideo” pozostaje możliwy.
- Przy ręcznym przełączeniu „Utwór” ↔ „Wideo” zapamiętuje pozycję i próbuje ją przywrócić, gdy obie wersje różnią się długością najwyżej o trzy sekundy. Przy większej różnicy nowa wersja zaczyna od początku.
- Zachowuje zsynchronizowane teksty, górny skrót ustawień, SoundProof, szare miniatury, poprawki reklam, odtwarzania w tle i obsługi MicroG RE.

## Ograniczenia i sprawdzenie

- Poprzedni APK miał już włączone ukrywanie reklam i promocji Premium. Zgłoszenie o nadal wyświetlanej reklamie wymaga identyfikacji konkretnego okna; to wydanie **nie potwierdza jej usunięcia**.
- Wysoka jakość 256 kb/s jest według dokumentacji YouTube Music dostępna użytkownikom Premium. Poprawka klienta nie zapewnia dostępu do strumienia, którego serwer nie udostępnia kontu. Odtwarzanie wersji albumowej może brzmieć inaczej niż dźwięk teledysku, ale nie jest gwarancją 256 kb/s.
- Porównanie długości nie wykrywa wszystkich innych miksów o tej samej długości. Jeśli wyszukanie wersji utworu nie znajdzie dokładnego odpowiednika, teledysk może nadal wystartować.
- Patcher zastosował 9 poprawek bez błędów. `apksigner verify`, `zipalign -c` i `adb install -r` przeszły na moto e40. Zachowano pakiet `app.morphe.android.apps.youtube.music`, versionCode `94752240` i certyfikat SHA-256 `78f9014291a991f9c4b73e883c1a2dae01da25ce7d8058f93319490fca58fb23`. Nie sprawdzono odtwarzania na otwartym telefonie; to APK do ręcznego testu.

SHA-256 APK: `5fc9e3f3071c9a8f8071cc6aa6479da2b52b10d02d9449d71022108990508a79`.

APK bazuje na lokalnym zestawie splitów YouTube Music 9.47.52. Oryginalny APK, dane konta i klucz podpisujący nie są w repozytorium. Do logowania bez roota nadal jest potrzebny MicroG RE.
