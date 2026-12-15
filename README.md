# Παλαιά Διαθήκη — Android App

Μινιμαλιστική, 100% **offline** εφαρμογή ανάγνωσης της Παλαιάς Διαθήκης (κατά τους Ο΄) με άμεση εναλλαγή μεταξύ των ερμηνειών **Ιωάννη Κολιτσάρα** και **Παναγιώτη Τρεμπέλα**, βασισμένη στο υλικό του `bibles.gr`.

## Δυνατότητες
- **Πλήρως Offline:** Όλα τα 50 βιβλία της Παλαιάς Διαθήκης (1.105 κεφάλαια, 28.629 στίχοι) βρίσκονται ενσωματωμένα σε τοπική βάση SQLite με FTS4 ευρετήριο.
- **Άμεση Εναλλαγή Ερμηνειών:** Segmented μπάρα (`Κολιτσάρας | Τρεμπέλας | Ο΄ | Παράλληλα`) με διατήρηση της θέσης ανάγνωσης στον ίδιο στίχο.
- **Γρήγορη Αναζήτηση:** Εύρεση λέξεων/φράσεων χωρίς να χρειάζονται τόνοι ή πολυτονικό (`εν αρχη`, `κυριος`), με φίλτρα ανά ερμηνεία και βιβλίο.
- **Τυπογραφία & Θέματα:** Γραμματοσειρές *Literata*, *Gentium Plus*, *Inter*· 4 θέματα (*Χαρτί*, *Σέπια*, *Νύχτα*, *AMOLED*), ρύθμιση μεγέθους/διαστίχου/στοίχισης, floating bottom navigation bar που κρύβεται αυτόματα στο scroll.
- **Αυτόματα Updates εκτός Play Store:** Ενσωματωμένος έλεγχος GitHub Releases με επαλήθευση `SHA-256` (και συμβατότητα με **Obtainium**).

---

## Δοκιμή στο κινητό σου (Android)

### 1. Μέσω καλωδίου USB ή Wireless Debugging (συνιστάται)
1. Στο κινητό σου: **Ρυθμίσεις → Σχετικά με το τηλέφωνο** → πάτα 7 φορές το *Αριθμός έκδοσης (Build number)* για να ανοίξουν οι **Επιλογές προγραμματιστή**.
2. Ενεργοποίησε το **Εντοπισμός σφαλμάτων USB (USB Debugging)** (ή **Ασύρματος εντοπισμός σφαλμάτων / Wireless Debugging** σε Android 11+).
3. Σύνδεσε το κινητό στο Mac και τρέξε:
   ```bash
   ~/Library/Android/sdk/platform-tools/adb devices
   ~/Library/Android/sdk/platform-tools/adb install -r app/build/outputs/apk/debug/app-debug.apk
   ```

### 2. Απευθείας εγκατάσταση APK
Αντέγραψε το αρχείο `app/build/outputs/apk/debug/app-debug.apk` στο κινητό σου (AirDrop/LocalSend/Drive/USB) και άνοιξέ το για εγκατάσταση.

---

## Πώς να βγάζεις Updates (GitHub Releases + In-App Updater)

1. **Δημιούργησε ένα release keystore (μία φορά μόνο — μην το χάσεις ποτέ):**
   ```bash
   keytool -genkey -v -keystore release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias oldtestament
   base64 -i release.jks | pbcopy
   ```
2. **Πρόσθεσε τα GitHub Secrets** στο repository σου (`Settings → Secrets and variables → Actions`):
   - `KEYSTORE_BASE64` (το base64 του `release.jks`)
   - `KEYSTORE_PASSWORD`
   - `KEY_ALIAS` (`oldtestament`)
   - `KEY_PASSWORD`
3. **Όρισε το repository σου** είτε στο `gradle.properties` (`githubRepo=username/repo`) είτε μέσα από την εφαρμογή (**Βιβλιοθήκη → Ενημερώσεις**).
4. **Για κάθε νέα έκδοση:** αύξησε `versionCode` και `versionName` στο `app/build.gradle.kts`, κάνε commit και push ένα tag:
   ```bash
   git tag v1.0.1
   git push origin v1.0.1
   ```
   Το GitHub Actions θα χτίσει αυτόματα το υπογεγραμμένο `old-testament-release.apk` + `checksums.sha256` και οι χρήστες θα παίρνουν την ενημέρωση μέσα από την εφαρμογή (ή μέσω **Obtainium**).
