# Konfiguracja konta YouTube

Wydanie 0.2.0 używa Google Identity AuthorizationClient i zakresu `https://www.googleapis.com/auth/youtube.readonly`. Ekran wyboru konta i zgody obsługują usługi Google Play. Nie jest potrzebny sekret klienta ani przekierowanie do własnego serwera.

Projekt Google Cloud wydania testowego: `cool-component-516022-q4` (YT-Custom). YouTube Data API v3 jest włączone. Ekran zgody ma odbiorców zewnętrznych i pozostaje w trybie testowym. Właściciel projektu dodaje adresy testerów w Google Auth Platform → Odbiorcy. Nie publikuj adresów testerów w repozytorium. Przed publicznym udostępnieniem logowania dokończ wymagania Google dotyczące publikacji i weryfikacji aplikacji.

Zarejestrowane pakiety Android:

| Aplikacja | Pakiet |
| --- | --- |
| Spokojny Video | `pl.ttc.spokojny.video` |
| Spokojna Muzyka | `pl.ttc.spokojny.music` |

Odcisk SHA-1 certyfikatu podpisującego opublikowane APK: `44:27:38:80:61:55:88:EC:77:34:6B:20:3A:E0:6D:6D:53:BC:C3:38`.

Samodzielnie zbudowane APK będzie zwykle miało inny podpis. Zarejestruj jego SHA-1 wraz z odpowiednią nazwą pakietu jako klienta Android w swoim projekcie Google Cloud, włącz YouTube Data API v3, dodaj zakres tylko do odczytu i własne konto testowe. Nie umieszczaj klucza podpisującego w repozytorium. AuthorizationClient identyfikuje aplikację przez pakiet i podpis, więc nie osadzamy sekretów OAuth w APK.

Po instalacji otwórz Bibliotekę lub Ustawienia, wybierz Połącz konto i zatwierdź dostęp tylko do odczytu. Token aplikacji pozostaje w pamięci procesu. Od wersji 0.2.2 aplikacja zapamiętuje wybór łączenia i automatycznie prosi usługi Google Play o dostęp na podstawie wcześniej udzielonej zgody przy następnym starcie. Odnawia też wygasły token; ponowne Połącz konto jest potrzebne, gdy Google wymaga interakcji, np. po cofnięciu zgody. Wybór Odłącz usuwa sesję lokalną i próbuje cofnąć zgodę Google. Dostęp można również cofnąć w [ustawieniach konta Google](https://myaccount.google.com/connections).

Subskrypcje i playlisty są pobierane stronicami po 50 elementów; przycisk Pokaż więcej pobiera następną stronę. Prywatne playlisty wymagają zgody właściciela konta. Prywatne filmy nie są odtwarzane przez publiczny ekstraktor. Rekomendacje Google i historia konta nie są importowane.

Automatyczne testy sprawdzają moduł Rust i integrację JNI. Logowanie na rzeczywistym telefonie i pobieranie biblioteki po zgodzie użytkownika wymagają osobnego testu urządzenia.
