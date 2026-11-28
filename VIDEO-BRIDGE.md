# Przejście ze starego MyTube Video

Wydanie `v0.2.12` (`versionCode 15`) jest jednorazowym mostkiem dla pakietu
`pl.ttc.spokojny.video`. Dotychczasowy updater pobiera je z GitHub Releases
jak zwykłą aktualizację. Po otwarciu aplikacja weryfikuje dołączony APK i
otwiera instalator nowego pakietu `app.morphe.android.youtube`. Android wymaga
osobnego potwierdzenia instalacji. Nowa aplikacja nie dziedziczy danych ani
ustawień starej.

Mostek zawiera testowy APK opublikowany w wydaniu
`playstore-test-2026-11-28`. Plik binarny nie jest częścią repozytorium. Przed
budową Video uruchom `scripts/prepare-video-bridge.ps1`; skrypt pobiera plik z
GitHuba i sprawdza SHA-256. Następnie zbuduj `:app:assembleVideoDebug` z
konfiguracją `mobile-env.ps1` z katalogu nadrzędnego. Podpis APK musi być
zgodny z poprzednimi wydaniami. Wydanie dotyczy wyłącznie Video; wariant Music
nie został tu zmieniony.
