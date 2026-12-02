# MyTube Music — tryb audio i zsynchronizowane teksty (test)

Testowa aktualizacja zmodyfikowanego YouTube Music 9.47.52. Zawiera wyłącznie APK Music; MyTube Video nie zmienia się.

## Zmiany

- Włącza przełączanie wersji audio i wideo utworu oraz opcję odtwarzania samego audio. Przełączenie wymaga dostępnej wersji danego utworu.
- Dodaje panel tekstów z przewijaniem do aktualnej linii, podświetlaniem słów, płynnym przejściem i dotknięciem linii, by przejść do jej czasu. Efekt zależy od tego, czy dostawca ma tekst z czasami dla danego nagrania.
- Źródła tekstów najpierw sprawdzają LRCLIB, potem Apple, QQ, NetEase i KuGou. Dopiero później próbują YouTube Music; dzięki temu brak Premium nie blokuje próby wyświetlenia tekstu z innego źródła. Nazwa i wykonawca utworu są wysyłane do dostawcy tekstu podczas wyszukiwania.
- Zachowuje górny skrót ustawień, SoundProof, szare miniatury, poprawki reklam, odtwarzania w tle i obsługi MicroG RE.

Poprawki usuwają lokalne ograniczenia przycisków; nie przyznają subskrypcji Premium ani dostępu do utworów, których serwer nie udostępnia temu kontu.

## Zakres sprawdzenia

Patcher zastosował 9 poprawek bez błędów. `apksigner verify` i `zipalign -c` przeszły. APK ma ten sam pakiet `app.morphe.android.apps.youtube.music`, versionCode `94752240` i certyfikat podpisujący SHA-256 `78f9014291a991f9c4b73e883c1a2dae01da25ce7d8058f93319490fca58fb23` co poprzednia aktualizacja. `adb install -r` zakończył się sukcesem na moto e40. API LRCLIB zwróciło zsynchronizowane teksty dla przykładowego „Alexander Hamilton”. Nie sprawdzono przełącznika ani panelu tekstów na odblokowanym telefonie; nie należy uważać tego za potwierdzenie działania na każdym koncie i utworze.

SHA-256 APK: `2b706c36847d78a8770fb9dc5fc8167930fc922101891623553b28cf9870de99`.

APK bazuje na pełnym zestawie splitów YouTube Music 9.47.52 pobranym lokalnie przez Sklep Play. Oryginalny APK, dane konta i klucz podpisujący nie są w repozytorium. Do logowania bez roota nadal jest potrzebny MicroG RE.
