# BLE MATRIX

Aplicație Android nativă (Kotlin) cu design inspirat de Matrix și Flipper Zero: fundal negru, cod binar 0/1 care cade continuu, efecte neon verzi și albastre.

## Descarcă APK-ul

**[⬇ BLEMatrix.apk](https://github.com/teo569774-png/ble-matrix/releases/download/latest/BLEMatrix.apk)**

APK-ul se construiește automat cu GitHub Actions la fiecare modificare a codului.

## Ce face

- **Buton Bluetooth mare.** Prima apăsare pornește scanarea Bluetooth LE reală. A doua apăsare oprește scanarea și conexiunea.
- **Dispozitive din apropiere:** nume, adresă, putere semnal (dBm), producător și dacă acceptă conexiuni.
- **Conectare GATT reală** la dispozitivul ales: arată CONNECTED / DISCONNECTED, serviciile găsite, iar unde e posibil numele, producătorul, modelul, firmware-ul și bateria.
- **Jurnal tehnic în timp real**, care se poate copia sau goli.
- **Branduri:** 18 branduri principale și alte branduri, 100 de modele, plus butonul „TOATE MODELELE”.

## Comportament responsabil

- Scanarea se oprește singură după 30 de secunde.
- Te conectezi doar la dispozitivul pe care îl atingi, o singură încercare, cu limită de 15 secunde și fără reîncercări automate.
- Aplicația nu trimite date către dispozitive și nu încearcă să se împerecheze (pairing).

## Cerințe

Android 8.0 sau mai nou, cu Bluetooth LE. Pe Android 9–11 trebuie pornită și Localizarea pentru ca scanarea să găsească dispozitive.
