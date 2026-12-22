# KoloFortuny (Paper 1.21.11)

Koło fortuny zbudowane z display entities (bez texturepacka): kolorowe pasy na przemian, przedmioty na pasach,
szprychy, piasta, czerwony wskaźnik u góry i napis nad kołem. Gracz klika w koło, koło się kręci i zwalnia,
a nagroda z miejsca pod wskaźnikiem trafia do jego ekwipunku.

## Budowanie
JDK 21 + Maven:  mvn clean package   ->  target/KoloFortuny-1.0.0.jar  ->  do folderu plugins/

## Użycie
1. Stań przed miejscem na koło i wpisz  /kolo create fortuna 24   (id, liczba miejsc, opcjonalnie promień)
2. /kolo edit fortuna   - w oknie wkładasz nagrody w poszczególne miejsca (1 = góra, dalej zgodnie z zegarem).
   Liczy się dokładnie ten przedmiot i ilość, którą włożysz (np. 16 diamentów = nagroda 16 diamentów).
   Puste miejsca nie są losowane.
3. Gracze klikają w koło (lewy lub prawy przycisk), albo admin: /kolo spin fortuna

## Komendy (uprawnienie kolo.admin, alias /kolofortuny, /wheel)
create, edit, spin, here, slots, radius, title, info, list, delete, reload
Kręcić może każdy z uprawnieniem kolo.spin (domyślnie wszyscy).
Ustawienia (czas, liczba obrotów, kolory, dźwięki): plugins/KoloFortuny/config.yml
