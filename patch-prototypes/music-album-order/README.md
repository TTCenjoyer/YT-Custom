# Prototyp poprawki albumu Music

`prepare_bundle.py` ustawia `Play album songs` jako domyślnie włączone oraz `Always play the song version` jako domyślnie wyłączone w istniejącym pakiecie poprawek Morphe. `merge_album.py` łączy wynik z aktualnym APK Music build 2, zachowując szare miniatury i aktualizator, po czym podnosi versionCode. Skrypty zakładają lokalny układ katalogów `work/private-patching/` opisany w projekcie. Do ich uruchomienia potrzebne są prywatnie pozyskany zestaw aplikacji, pakiet poprawek oraz narzędzia Android; repo nie zawiera tych plików ani klucza podpisującego.

Wersja jest eksperymentalna. Sprawdzono składanie DEX, podpis i instalację; działania kolejki w UI jeszcze nie potwierdzono.
