# Testowe aplikacje na bazie YouTube z oryginalnymi ikonami

Te APK są modyfikacjami aplikacji Google zainstalowanych przez Play Store na
telefonie testowym. Nie powstały z kodu Kotlin/Rust w tym repozytorium i nie
aktualizują pakietów `pl.ttc.spokojny.*`. Nie dołączamy oryginalnych APK ani
klucza podpisującego do źródeł Git.

| Aplikacja | Wersja źródłowa | Pakiet po modyfikacji | SHA-256 APK |
| --- | --- | --- | --- |
| MyTube | YouTube 21.47.483 | `app.morphe.android.youtube` | `6b3e6816d855efe34717a440dce0865ec19d878c8ece0cc15776dc7e18602f88` |
| MyTube Music | YouTube Music 9.47.52 | `app.morphe.android.apps.youtube.music` | `82f7722dd1c476ff3bb6fe28a243373b2d63dbac01b46a2157135bd183018905` |

Użyto Morphe Desktop 2.5.0-dev.2 i Morphe Patches 2.5.0-dev.3. Oba warianty
mają `Custom branding`: własną nazwę i `appIcon=original`, co zachowuje ikonę
źródłowej aplikacji. MyTube ma poprawki: AI channel filter, Custom branding,
Disable Shorts resuming on startup, Ghost mode, GmsCore support, Hide Shorts
components, Hide ads, Hide layout components, Remove background playback
restrictions i Navigation bar. W lokalnej kopii pakietu poprawek ustawiono
domyślne ukrywanie Shorts w nawigacji, głównej, wyszukiwaniu, subskrypcjach,
historii i powiadomieniach. Music ma Custom branding, GmsCore support, Hide
ads i Remove background playback restrictions.

Do logowania bez roota potrzebny jest osobno instalowany
[MicroG RE 7.4.0 dla arm64](https://github.com/MorpheApp/MicroG-RE/releases/download/7.4.0/microg-7.4.0-icon-arm64-v8a.apk).
Jest to oprogramowanie zewnętrzne i użytkownik sam wprowadza w nim dane konta.
Nie testowano logowania, odtwarzania przy wygaszonym ekranie ani zachowania
spersonalizowanej głównej na koncie użytkownika.

Oba APK mają ten sam certyfikat co wcześniejsze testowe APK z wydania
`playstore-test-2026-11-28`. Zmiana ikon została zbudowana przy tym samym
numerze wersji aplikacji; `adb install -r` obu na moto e40 przeszedł. Ikony
zachowują zasoby XML ze źródłowych APK. Jest to testowe wydanie; dokładny
zestaw poprzednich poprawek potwierdzono raportami patchera.
