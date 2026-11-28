# Prywatność YT-Custom

Dotyczy aplikacji MyTube i MyTube Music (wcześniej Spokojny Video i Spokojna Muzyka).

Ustawienia, zainteresowania, lokalna historia, zapisane nagrania oraz blokowane i wyróżnione kanały są przechowywane na urządzeniu. Tryb jednorazowy pomija zapis nowych odtworzeń do lokalnej historii. Usunięcie danych aplikacji w ustawieniach Androida usuwa dane lokalne.

Jednorazowy profil z wydania 0.2.10 zawiera ogólne hasła wywnioskowane ze zrzutów strony głównej. Aplikacja zapisuje je jako lokalne zainteresowania; samych zrzutów ani historii konta nie zawiera. Hasła są wysyłane do YouTube tylko przy zwykłym wyszukiwaniu propozycji. Można je edytować lub usunąć w ustawieniach.

Opcjonalny import Google Takeout czyta wskazany ZIP lub `watch-history.json` lokalnie. Do ustawień aplikacji trafia najwyżej 300 ostatnich różnych obejrzanych filmów i nazwy kilku często oglądanych kanałów. Aplikacja nie przesyła archiwum ani jego zawartości na serwer autora. Wyczyszczenie historii i uczenia w ustawieniach usuwa zaimportowaną historię; zaimportowane nazwy kanałów można usunąć z pola zainteresowań.
MyTube Music wybiera z eksportu zdarzenia oznaczone jako YouTube Music lub pochodzące z `music.youtube.com`; MyTube używa pozostałych zdarzeń YouTube. Każda aplikacja zapisuje wynik osobno.

Podstawowe połączenie z Google prosi o odczyt danych YouTube (`youtube.readonly`). Token trafia z usług Google Play do pamięci aplikacji i służy do bezpośrednich zapytań HTTPS do oficjalnego YouTube Data API: odczytu subskrypcji, playlist, elementów playlist i danych kanałów. W MyTube dopiero kliknięcie Subskrybuj lub Anuluj subskrypcję może otworzyć osobną zgodę Google na zakres `youtube`, pozwalający zarządzać kontem YouTube. Ten dodatkowy token służy do sprawdzenia statusu i wykonania wybranej zmiany subskrypcji; nie jest zapisywany na dysku. Żaden token nie jest wysyłany do serwera autora. Usługi Google Play niezależnie zarządzają kontem i zgodą Google. Aplikacja nie otrzymuje hasła Google.

Listy konta pozostają w pamięci procesu. Wybranie Odłącz usuwa je z interfejsu, usuwa token lokalny i podejmuje próbę cofnięcia dostępu Google. Zgodę można także usunąć w [ustawieniach połączeń konta Google](https://myaccount.google.com/connections). Od wersji 0.2.2 aplikacja zapamiętuje lokalnie wybór automatycznego łączenia i odnawia wcześniej udzielony dostęp przez usługi Google Play przy starcie oraz po wygaśnięciu tokenu. Nie zapisuje tokenu na dysku. Odłącz wyłącza automatyczne łączenie. Jeśli Google wymaga ponownej zgody, aplikacja poprosi o połączenie konta. Nie zapisujemy kopii biblioteki na serwerze. Przypięcia w MyTube Music zapisują na urządzeniu tylko identyfikatory wybranych playlist. Tytuły i adresy okładek przypiętych playlist są pobierane po połączeniu z Google. Odłączenie konta usuwa lokalne przypięcia.

Wyszukiwanie, miniatury i publiczne strumienie są pobierane z usług YouTube/Google przez NewPipe Extractor i biblioteki Androida. Dostawcy tych usług otrzymują niezbędne zapytania i adres IP. Lokalne wykluczenie nagrania z rekomendacji nie ukrywa zapytań sieciowych przed dostawcą internetu ani serwisem YouTube.

Aktualizator łączy się z GitHubem, aby sprawdzić wydania i pobrać odpowiedni APK. Można go wyłączyć w ustawieniach aplikacji. Aplikacje nie zawierają własnego serwera analitycznego i nie sprzedają ani nie przekazują danych konta reklamodawcom.

Obowiązuje również [polityka prywatności Google](https://policies.google.com/privacy). Pytania dotyczące kodu lub zgłoszenia dotyczące obsługi danych można kierować przez [repozytorium projektu](https://github.com/TTCenjoyer/YT-Custom). Nie publikuj tokenów ani prywatnych danych konta w zgłoszeniach.
