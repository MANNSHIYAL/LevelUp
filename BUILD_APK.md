# Get the APK without Android Studio

GitHub builds the APK for you, free, in about 5 minutes.

1. Create a free account at github.com and click **New repository**. Name it `hunter-system`, keep it **Private**, and create it.
2. Unzip `SoloFocus-step2.zip` on your PC. On the repo page click **uploading an existing file** and drag in everything *inside* the `SoloFocus` folder (including the hidden `.github` folder). Click **Commit changes**.
   - If the hidden `.github` folder is missing after upload, click **Add file > Create new file**, type `.github/workflows/build-apk.yml` as the name and paste the contents of that file from the zip.
3. Open the **Actions** tab. The "Build APK" run starts by itself. Wait for the green check mark. (If it does not start, click "Build APK" on the left, then **Run workflow**.)
4. Click the finished run, scroll to **Artifacts** and download `hunter-system-apk`. Unzip it to get `app-debug.apk`.
5. Send the APK to your phone (USB, Drive or email). Tap it. Android will ask you to allow installs from that source: allow it, then install.

If the run fails (red cross), open it, copy the error text from the failed step and send it to me. I will fix it.

## Updating the app
From this version the APK is signed with a fixed key (app/hunter-debug.keystore, committed on purpose), so each new build installs over the old one and keeps your data. Builds made before this used a random key; moving to this one needs a single uninstall (see below).
