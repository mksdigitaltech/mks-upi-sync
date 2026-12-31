# MKS UPI Sync (Native Android Companion APK)

A lightweight native Android `NotificationListenerService` app that forwards Paytm Business, PhonePe Business, BharatPe, Google Pay Business, Freecharge, MobiKwik, Airtel Payments Bank & HDFC SmartHub payment notifications directly to your **MKS UPI Gateway** webhook (`/api/v1/notify-sync.php?token=...`).

## Build `.apk` in 3 Minutes (No PC / Android Studio Needed)
1. Create a free repository on GitHub (e.g. `mks-upi-sync`).
2. Upload all files from this ZIP (including `.github/workflows/build-apk.yml`).
3. Go to the **Actions** tab on GitHub -> click **Build MKS UPI Sync APK** -> wait ~2–3 minutes.
4. Download **`mks-upi-sync-apk`** artifact -> unzip to get **`app-debug.apk`**.
5. Rename it to **`mks-upi-sync.apk`** and upload it to your server at:
   `/www/wwwroot/PgUpi/public/downloads/mks-upi-sync.apk`
6. Merchants can immediately download it from **`https://yourdomain.com/sync-app.php`**!
