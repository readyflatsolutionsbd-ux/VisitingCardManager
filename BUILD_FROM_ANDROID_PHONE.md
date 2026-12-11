# Build the APK using only an Android phone

This project includes a GitHub Actions workflow at `.github/workflows/android-apk.yml`.
It builds a debug APK in GitHub's cloud and makes it available to download as an artifact.

## Steps
1. Extract this ZIP on your Android phone using your Files app. Keep the `VisitingCardManager` folder structure, including the hidden `.github` folder.
2. In Chrome, open https://github.com and sign in or create a free account.
3. Create a **new public repository** named `VisitingCardManager` (public repositories can use GitHub-hosted Actions on the free plan within current usage limits).
4. Open the new repository, choose **Add file > Upload files**.
5. In your phone's file picker, open the extracted `VisitingCardManager` folder and upload its contents, including the `.github` folder. If the file picker hides dot-folders, enable “show hidden files” in the Files app. Do not upload only the ZIP file.
6. Commit the uploaded files to the `main` branch.
7. Open the repository's **Actions** tab. Select **Build Android APK** and, if prompted, enable workflows. The workflow also starts automatically after the first commit if GitHub detects it.
8. Wait for the run to finish with a green check mark. Open the completed run, scroll to **Artifacts**, and download `VisitingCardManager-debug-apk`.
9. Extract the downloaded artifact ZIP. It contains `app-debug.apk`. Tap it to install. If Android blocks the install, allow Chrome or Files to install unknown apps in Android Settings, then retry.

## Notes
- The GitHub repository will contain your app's source code. Do not upload personal visiting-card images or contact data.
- This is a debug APK for personal testing, not a Play Store release.
- The APK is not built until the GitHub Actions workflow completes successfully.


## New in v1.3
Camera scans now automatically save readable cards to the on-device database. Export CSV uses the same eight columns as the supplied Visiting Card Vault sheet. Existing saved cards are retained during the database upgrade.
