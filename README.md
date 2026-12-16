# Flipper RO

Aplicație Android nativă (Kotlin + Android SDK), inspirată de Flipper Zero, cu interfață neagră și portocalie, complet în limba română.

## Descarcă

**[⬇ FlipperRO.apk – ultima versiune](../../releases/latest/download/FlipperRO.apk)**

APK-ul este construit automat de GitHub Actions la fiecare modificare. Pe telefon: deschide linkul, descarcă și permite „Instalare din surse necunoscute”.

## Funcții (toate folosesc hardware real)

| Funcție | Ce face | Hardware necesar |
| --- | --- | --- |
| Bluetooth BLE | Scanare, nume, adresă, RSSI, putere TX, servicii anunțate, conectare GATT și listare servicii/caracteristici | Bluetooth LE în telefon |
| Wi-Fi | SSID, BSSID, semnal, viteză, frecvență, IP, gateway, DNS, diagnosticare (gateway, DNS, HTTPS) | Wi-Fi |
| NFC | UID, tehnologii, ATQA/SAK, NDEF (text, link), MIFARE Classic (chei publice), Ultralight/NTAG; scriere text/link | Cip NFC |
| Infraroșu | Telecomandă Samsung, LG (NEC), Sony (SIRC), Philips (RC5), NEC personalizat, coduri brute pentru aer condiționat | Blaster IR (ex: Xiaomi) sau Flipper Zero prin USB |
| RFID 125 kHz | Decodare automată EM4100 de la RDM6300 + comenzi Flipper „rfid read” | Cititor extern prin USB OTG |
| Sub-GHz | Terminal pentru Flipper Zero („subghz rx …”) sau CC1101 cu firmware serial | Hardware extern prin USB OTG |
| USB | VID/PID, producător, interfețe, terminal serial (CDC, FTDI, CH34x, CP210x, PL2303) | USB OTG |
| Senzori | Busolă, accelerometru, giroscop, magnetometru, lumină, presiune etc. + lista tuturor senzorilor | Senzorii telefonului |
| Rețea | Ping, DNS, test port TCP, scanarea subrețelei /24 proprii | — |
| Coduri QR | Scanare cu camera (ZXing) și generare | Cameră |
| Morse | Text ⇄ Morse, redare audio și cu lanterna | Difuzor / bliț |
| Parole | Generator local cu `SecureRandom`, entropie | — |
| Fișiere | Navigare în folderele aprobate (Storage Access Framework), deschidere, trimitere | — |

Dacă telefonul nu are hardware-ul necesar, aplicația spune clar ce lipsește și ce accesoriu trebuie conectat. Nu se afișează rezultate inventate.

## Construire locală

```
gradle assembleDebug
```
Cerințe: JDK 17, Android SDK 34, Gradle 8.7.

## Testare

Fiecare funcție trebuie verificată pe hardware compatibil: telefon cu NFC și IR, tag-uri NFC, cititor RDM6300, Flipper Zero, adaptor OTG.

## Utilizare legală

Folosește funcțiile radio, NFC, RFID, IR și de scanare a rețelei doar pe dispozitive și sisteme proprii sau pentru care ai autorizare. Transmisia radio trebuie să respecte frecvențele și puterile permise de ANCOM.
