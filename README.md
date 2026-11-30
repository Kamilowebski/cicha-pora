# Cicha pora

Cicha pora to aplikacja na Androida 8 lub nowszego. Po naciśnięciu **Włącz cichą porę** telefon przechodzi w tryb wibracji, ekran przyciemnia się do minimum, a wbudowana kołysanka gra w pętli także po zgaszeniu ekranu. Aplikacja działa offline.

## Instalacja

1. Pobierz plik `Cicha-pora.apk` z [wydań GitHuba](https://github.com/Kamilowebski/cicha-pora/releases) i otwórz go na telefonie. Android może poprosić o zezwolenie na instalację z aplikacji, w której otwierasz plik.
2. Otwórz aplikację i naciśnij **Włącz cichą porę**. Przy pierwszym uruchomieniu nadaj dostęp do zmiany ustawień systemowych i trybu **Nie przeszkadzać**.
3. Wybierz **Zakończ** w aplikacji lub w powiadomieniu, aby zatrzymać kołysankę i przywrócić poprzednie ustawienia ekranu i dzwonka.

Licznik pokazuje czas od rozpoczęcia sesji, także przy zgaszonym ekranie. Po zakończeniu aplikacja wyświetla czas ostatniej sesji.

## Budowanie

Potrzebujesz JDK 17 lub nowszego, Android SDK Platform 35, Android SDK Build-Tools 35.0.1 oraz polecenia `zip`. Ustaw `ANDROID_HOME` na ścieżkę Android SDK i uruchom `./build.sh`. Skrypt zapisze wyrównany APK w `build/Cicha-pora-unsigned.apk`. Do instalacji podpisz go swoim kluczem za pomocą `apksigner`. Aktualizacje wymagają tego samego klucza, którym podpisano zainstalowaną wersję.

## Licencja

Kod aplikacji jest objęty licencją [MIT](LICENSE). Wbudowana kołysanka pochodzi z nagrania dostarczonego przez użytkownika. Licencja MIT dotyczy kodu. Prawa do nagrania należą do jego właścicieli.
