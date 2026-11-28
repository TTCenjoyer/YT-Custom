# Przejście ze starego MyTube Video

Wydanie `v0.2.12` (`versionCode 15`) jest jednorazowym mostkiem dla pakietu
`pl.ttc.spokojny.video`. Wydanie `v0.2.13` (`versionCode 16`) dodaje mostek
dla `pl.ttc.spokojny.music`. Dotychczasowy updater pobiera właściwy APK z
GitHub Releases jak zwykłą aktualizację. Po otwarciu aplikacja weryfikuje
dołączony APK i otwiera instalator nowego, osobnego pakietu. Android wymaga
potwierdzenia instalacji. Nowa aplikacja nie dziedziczy danych ani ustawień
starej.

Mostki zawierają testowe APK opublikowane w wydaniu
`playstore-test-2026-11-28`. Pliki binarne nie są częścią repozytorium. Przed
budową uruchom `scripts/prepare-video-bridge.ps1` lub
`scripts/prepare-music-bridge.ps1`; skrypt pobiera odpowiedni plik z GitHuba i
sprawdza SHA-256. Następnie zbuduj właściwy wariant `:app:assembleVideoDebug`
lub `:app:assembleMusicDebug` z konfiguracją `mobile-env.ps1` z katalogu
nadrzędnego. Podpis APK musi być zgodny z poprzednimi wydaniami.
