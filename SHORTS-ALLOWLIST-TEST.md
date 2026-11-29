# Kandydat do testu: wyjątki Shorts dla kanałów

Testowy MyTube Video zachowuje zmiany z wydania
`settings-shortcut-test-2026-11-29`. W Morphe → Shorts pojawia się wiersz
„Kanały z dozwolonymi Shorts”. Można tam wpisać `@handle`, identyfikator
`UC…` lub link do kanału, po jednym wierszu. Lista jest przechowywana
lokalnie. Zwykłe dotknięcie górnej ikony otwiera ustawienia Morphe; długie
przytrzymanie otwiera bezpośrednio edytor listy.

Filtr ma ukrywać obce Shorts w głównej, wyszukiwaniu i subskrypcjach, a
zachować Shorts kanałów z listy. Rozpoznawanie opiera się na danych kanału
w buforze poszczególnego kafelka. W aktualnym YouTube nie sprawdzono na
urządzeniu, czy każdy kafelek zawiera te dane, ani czy półki mieszanych
kanałów wyglądają poprawnie. To **kandydat do testu**, nie potwierdzona
funkcja. Wcześniejsze prototypy `shorts-test` i `shorts-settings-test` miały
wadliwy wyjątek nagłówka i nie mogą być używane.

Sprawdzono parser listy, statycznie strukturę haka, podpis, wyrównanie APK,
pakiet, wersję i instalację przez `adb install -r` na moto e40. Ekran USB Lab
jest przypięty, więc nie sprawdzono działającego interfejsu ani kanałów.
Po instalacji testowej przywrócono na telefonie wydany APK Video.

Źródło reguł: `patch-prototypes/ShortsAllowlist.java`; zmiany integracji w
`patch-prototypes/shorts-allowlist.diff`. APK, klucz podpisujący i dane
konta nie są częścią źródeł Git.
