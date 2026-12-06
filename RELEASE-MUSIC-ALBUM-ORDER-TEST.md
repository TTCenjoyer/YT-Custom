# MyTube Music — kolejność utworów albumu (test)

**Wynik testu z 6 grudnia 2026:** użytkownik nadal widzi błędne etykiety Hamiltona w tym APK. Te same powtórzenia tytułu „Alexander Hamilton” występują w oficjalnym YouTube Music na komputerze, gdzie rzeczywisty dźwięk jest poprawny. W albumie Hazbin Hotel utwory „Clean It Up!” i „Love In A Bottle” są na stronie albumu i grają po bezpośrednim kliknięciu, ale znikają z kolejki również na komputerze. To wydanie nie naprawia tych błędów metadanych i kolejki źródłowej; pozostaje jedynie eksperymentalnym testem poprawki Morphe. `updates/music.json` nadal wskazuje build 2.

Eksperymentalna poprawka dla albumu „Hamilton (Original Broadway Cast Recording)”. Użytkownik potwierdził, że wyłączenie „Always play the song version” usuwa przeskoki z „Stay Alive” i „Farmer Refuted” do „Alexander Hamilton”, lecz w nowej kolejce wciąż widać zduplikowane utwory i mieszane okładki. Ten APK włącza poprawkę Morphe „Play album songs”, która używa powiązanych utworów albumu przy budowie kolejki. Automatyczna, późniejsza podmiana wersji utworów jest domyślnie wyłączona.

- Pakiet: `app.morphe.android.apps.youtube.music`
- versionCode: `94752242`, build aktualizatora 3
- SHA-256 APK: `5656221ba9015e7358833cfa7213e1ef8b482f273167608712ce8146c4de2f33`
- Rozmiar: 73497877 bajtów
- Podpis: ten sam certyfikat Morphe co poprzednie MyTube Music

Zachowano szare miniatury, filtry, teksty i przycisk „Sprawdź aktualizacje” z Music build 2. Patcher zastosował 10 poprawek bez błędów; `apksigner verify`, `zipalign -c`, sprawdzenie pakietu i instalacja nad buildem 2 przeszły. Na telefonie laboratoryjnym przywrócono potem build 2. UI i poprawności albumu nie przetestowano na odblokowanym telefonie. Użytkownik powinien sprawdzić kolejność, duplikaty, okładki i odtwarzanie „Stay Alive” oraz „Farmer Refuted”.

`updates/music.json` nadal wskazuje build 2, więc przycisk aktualizacji nie proponuje tej wersji eksperymentalnej. APK jest do ręcznej instalacji. Pliki źródłowe `patch-prototypes/music-album-order/` opisują lokalne złożenie poprawki; wymagają oryginalnego APK i pakietu poprawek Morphe. Nie zawierają oryginalnego APK ani klucza podpisującego.
