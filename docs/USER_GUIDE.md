# Smart Scan Pro – Worldwide · User guide

Smart Scan Pro works **100 % offline**: no account, no subscription, no API key, no server.
The app has **no Internet permission**: nothing you scan or create ever leaves your phone.

## Home screen
| Button | What it does |
|---|---|
| **Scan Barcode** (big blue card) | Opens the camera scanner |
| **Create Barcode** | Full generator for every linear format + Data Matrix, Aztec, PDF417 |
| **Create QR Code** | QR generator for 11 content types with colors, shapes and logo |
| **History** | All scans and created codes |
| **Quick Barcode Creation** | 8 common formats, type and get the code instantly |
| **More Formats** | GS1-128, ITF-14, ITF, MSI, Code 11, UPC-E, Data Matrix, Aztec, PDF417 |
| **Series Creation** | Many codes at once (list or numbered sequence) |
| **Settings** | Theme, language, scanner, export, privacy |

Order and visibility of the buttons: *Settings → Customize home screen*.
Long-press the app icon for the **Scan** and **Create QR** shortcuts. Sharing an image to the app scans it.

## Scanner
* Automatic detection of QR, Data Matrix, Aztec, PDF417, EAN-13/8, UPC-A/E, Code 128/39/93, Codabar, ITF (ITF-14, GS1-128 recognised).
* **Flash**, **zoom** (slider or pinch), **tap to focus**, front/back camera.
* **Gallery**: scan a picture (several codes in one picture are all listed).
* **Batch scan** (stack icon): codes are collected one after another, duplicates ignored; copy or share the whole list.
* Result card: open, call, add contact, connect to Wi-Fi, send SMS / e-mail, open map, add to calendar, copy, share.
* **Dangerous link protection**: every link is analysed offline (http, IP address, look-alike characters, shorteners, risky extensions, phishing words, fake brands, APK downloads, scripts). Suspicious links show a warning before opening.

## Barcode generator
Formats: EAN-13, EAN-8, UPC-A, UPC-E, Code 128, Code 39, Code 93, Codabar, Code 11, ITF-14, ITF, MSI, GS1-128 (+ Data Matrix, Aztec, PDF417).
* Live preview, automatic validation and **automatic correction** (check digit added or fixed, lowercase → uppercase for Code 39, accents removed, odd ITF padded…). Tap *Use …* to keep the corrected value.
* Customize: bar/background colors (presets or custom HSV/HEX), text on/off, text size, height, quiet zone, export resolution up to 4096 px.
* GS1-128 input: `(01)09501101530003(17)271231(10)LOT1` (GTIN check digit fixed automatically).

## QR generator
Website, Text, Wi-Fi, Contact (vCard 3.0), Phone, SMS, E-mail, WhatsApp, GPS location, Calendar event, Social media (10 networks).
Style: color, gradient, background, corner color, module shape (square, rounded, dots, diamond), corner shape (square, rounded, circle), logo in the center (error correction H automatically), margin, HD export.
The app checks that a styled QR is still readable and warns you if it is not.

## Export & share (every generator and history entry)
PNG · JPG · PDF (A4) · save to Gallery (Pictures/SmartScanPro) · Print · Share (any app, WhatsApp, Bluetooth, e-mail).
Series: multi-page PDF label sheet, all images shared at once, printable A4 sheet.

## History
Scans and created codes with date/time, instant search, filters (All / Scans / Created / Favorites), favorites, copy, share, delete one, **multi-select** (long-press), delete all, export **CSV** (Excel compatible, UTF-8) or **PDF**.

## Languages
English, Français, العربية (right-to-left), Español, Deutsch, Italiano, Português, Türkçe, 中文, 日本語.
The phone language is used automatically; change it in *Settings → Language*.

## Limits
* Code 11 and MSI can be generated but cannot be read by the camera (no open-source offline reader supports them reliably).
* "Search online" for product codes opens your browser and therefore needs Internet (optional).
