# Testowe filtry w aktualnych MyTube i MyTube Music

Baza: wydanie `playstore-icons-2026-11-29`. Pakiety, oryginalne ikony i
certyfikat Morphe są zachowane. APK w tym wydaniu mają ten sam `versionCode`
co poprzednie, więc są ręczną aktualizacją testową, a nie wdrożeniem
automatycznego aktualizatora.

## Zmiany

- Video: domyślnie włączono filtr kanałów z listy AiSList na stronie głównej
  i w wynikach wyszukiwania oraz przyciski trybu Ghost do odtwarzania bez
  dodawania filmu do historii. Tryb sesji Ghost nie włącza się sam.
- Music: dodano poprawkę SoundProof. Domyślnie pomija utwory artystów
  sklasyfikowanych przez społeczność jako AI przy minimum 70% głosów i
  trzech głosach.
- Oba: eksperymentalny filtr odcieni szarości dla dużych `ImageView`. Nie
  zmienia obrazu odtwarzanego filmu. Miniatury rysowane innym mechanizmem
  mogą pozostać kolorowe.
- Poprzednie poprawki blokujące reklamy, pozwalające na odtwarzanie w tle
  oraz ukrywające Shorts pozostają w Video; Music zachowuje własne blokowanie
  reklam i odtwarzanie w tle.

Kod prototypu filtra szarości jest w `patch-prototypes/GrayThumbnails.java`,
a różnice ustawień Morphe w `patch-prototypes/morphe-settings.diff`. Pozostałe
źródła poprawek są rozwijane w lokalnym `work/private-patching/` i upstream
Morphe. Oryginalne APK i klucz podpisujący nie są w repo.

## Zakres sprawdzenia

Oba APK złożyły się, mają poprawne podpisy zgodne z poprzednim wydaniem,
zachowują nazwy pakietów i zainstalowały się przez `adb install -r` na moto
e40. Telefon testowy ma przypięty ekran USB Lab; uruchomienia aplikacji i
wyglądu miniatur na zalogowanym telefonie nie sprawdzono. Użytkownik
sprawdza na własnym telefonie.

## Otwarte wymagania

Filtr Shorts nie ma jeszcze listy wyjątków dla kanałów. Tryb Ghost dotyczy
oglądania, ale nie gwarantuje, że pojedyncze zapytanie wyszukiwania nie
zostanie zapisane przez Google. Nie ma automatycznej akcji „Nie polecaj
kanału” dla AI poniżej 100 tys. wyświetleń. Nie ma jeszcze automatycznego
aktualizatora dla nowych pakietów. Filtr szarości wymaga sprawdzenia na
telefonie i ewentualnego rozszerzenia na obrazy rysowane przez Litho.

## Następna testowa aktualizacja: skrót ustawień

W wydaniu `settings-shortcut-test-2026-11-29` oba APK mają widoczny przycisk
ustawień w górnym pasku. Krótkie dotknięcie ma otwierać ustawienia Morphe,
gdzie są przełączniki filtrów; sprawdzenie na ekranie telefonu pozostaje
otwarte. Video korzysta z dołączonej już poprawki Navigation bar; Music
dostał tę poprawkę jako szóstą. Konfiguracja Music jest w
`patch-prototypes/music-settings-shortcut.json`. Zachowano wcześniejsze
filtry i podpisy. Instalacja obu APK na moto e40 przeszła. W Music podczas
budowania potrzebne były wszystkie zasoby z zestawu split APK; wariant
zawierający tylko `base.apk` został odrzucony przez instalator.
