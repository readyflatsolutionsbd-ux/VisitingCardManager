# Visiting Card Manager — Android source project (v1.1)

## Added in this update
- Take a photo of the front of a visiting card using the phone camera
- Import a card image from the gallery
- Attach a second/back-side image using camera or gallery
- On-device text recognition (ML Kit) and editable extracted fields
- Search across name, company, designation, phone, WhatsApp and email
- Export contact fields to CSV (open with Excel or Google Sheets)
- Possible duplicate warning based on matching phone number or email
- Local Room database migration that preserves existing card records
- 1,000-card limit and private on-device image storage

## Build and install
1. Download and extract this ZIP on a computer.
2. Open the extracted `VisitingCardManager` folder in Android Studio.
3. Allow Gradle sync. Install Android SDK 35 if Android Studio asks.
4. Select **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
5. Transfer the generated APK to your Android phone and install it.

The project is source code, not a ready-built APK. Android Studio on a computer is required to compile it. Internet is needed for the first Gradle dependency download.

## Important data note
Images and the database are kept in this app's private phone storage. Uninstalling the app or clearing its data can erase them. Export your CSV regularly. CSV export includes the saved image file paths as references, not the image files themselves. A portable full-image backup/restore feature is not included yet.

## OCR note
OCR is processed on the device. Automatic field assignment is best-effort; names, company and address can be misidentified depending on the card layout. Review every card before saving.

## Build using an Android phone (no computer)
See `BUILD_FROM_ANDROID_PHONE.md`. A GitHub Actions workflow is included in `.github/workflows/android-apk.yml` to build the APK in the cloud.


## Camera scan and automatic sheet saving (v1.3)
- Tap **+ > Use camera** to capture the front of a visiting card.
- ML Kit OCR reads the captured image and extracts available name, company, phone, email, website and address text.
- When readable text is found, the app automatically saves the card and its photo to the phone's local database.
- If no text is readable, the storage limit is reached, or a possible duplicate is found, the app opens the review form instead of silently saving.
- Open any saved card to correct its details, add a tag, or attach the back image.
- **Export CSV** creates a sheet with the columns: ID, Name, Company, Phone, Email, Tag, Photo URL, Created At.
- Existing v1.2 databases are upgraded automatically; saved cards are preserved.
