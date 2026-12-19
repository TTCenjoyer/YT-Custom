# MyTube Video — lokalna kolejka (test)

Eksperymentalny APK Video build 4 dodaje poprawkę Morphe „Add to queue” z domyślną kolejką `LOCAL`, przechowywaną na urządzeniu. Jest to test odpowiedzi na zgłoszenie, że „Dodaj do kolejki” prowadzi do ekranu Premium. Nie odblokowuje serwerowej kolejki Premium.

- Pakiet: `app.morphe.android.youtube`
- versionCode: `1561317019`
- SHA-256 APK: `25ffb7dd463810e404cd7748cd6da25156cc5161e70296f8221b048f0610abb7`
- Rozmiar: 136343890 bajtów
- Podpis: ten sam certyfikat Morphe co poprzednie MyTube Video

Zachowano poprawki Video build 3, w tym filtry, przycisk ustawień i aktualizator. Zweryfikowano podpis, wyrównanie ZIP, pakiet i instalację nad buildem 3. Nie sprawdzono działania kolejki w otwartej aplikacji, ponieważ telefon testowy ma przypięty ekran USB Lab. Użytkownik może ręcznie zainstalować APK i sprawdzić, czy akcja „Dodaj do kolejki” otwiera lokalną kolejkę oraz czy odtwarzają się następne filmy.

Po zgłoszeniu, że kolejka nadal kieruje do Premium, sprawdzono, że `updates/video.json` wskazywał build 3 bez poprawki kolejki. Feed wskazuje teraz ten testowy build 4, więc przycisk „Sprawdź aktualizacje” może go pobrać. Działanie kliknięcia i odtwarzania na telefonie użytkownika nadal wymaga potwierdzenia. MyTube Music nie zmieniono.
