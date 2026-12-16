# Recharge Hub — Setup, Provider Integration & APK Release Guide

## 1. What Is Required for Live Production Transactions
The Android app and backend are architected with clean provider adapters and **never store secret API keys in the APK**. To switch from **DEMO SANDBOX MODE** to **LIVE VERIFIED MODE**, you need:

1. **Merchant Payment Gateway Account (Razorpay)**:
   - Approved Razorpay Merchant KYC account.
   - `RAZORPAY_KEY_ID` (public checkout key — safe for backend order response / Android checkout config).
   - `RAZORPAY_KEY_SECRET` (server-side ONLY in backend `.env` / Secret Manager).
   - `RAZORPAY_WEBHOOK_SECRET` (configured in Razorpay Dashboard -> Webhooks -> `https://<your-domain>/api/v1/webhooks/razorpay`).
2. **Authorized Recharge Aggregator Account (e.g., MPay4U / BBPS Partner)**:
   - Merchant onboarding & IP whitelisting with MPay4U or an authorized BBPS Operating Unit.
   - `MPAY4U_API_KEY`, `MPAY4U_API_SECRET`, `MPAY4U_WEBHOOK_SECRET`.
   - Official `MPAY4U_SANDBOX_URL` and `MPAY4U_LIVE_URL` provided in your partner portal.
3. **Backend Hosting + PostgreSQL**:
   - Deploy `/backend` to Cloud Run / Railway / Render / VPS behind HTTPS.
   - Run `/backend/migrations/001_init.sql` against your PostgreSQL database.
   - Configure `DATABASE_URL`, `ALLOWED_ORIGINS`, `RECHARGE_SANDBOX_MODE=false`, and Firebase Admin service credentials (`GOOGLE_APPLICATION_CREDENTIALS`).

---

## 2. Backend Quick Start
```bash
cd backend
npm install
psql "$DATABASE_URL" -f migrations/001_init.sql
cp ../.env.example .env   # Fill in DATABASE_URL, RAZORPAY_*, MPAY4U_*
npm run build && npm start
```

---

## 3. Android App & APK / AAB Build Instructions
### Debug APK
```bash
./gradlew :app:assembleDebug
# Output: app/build/outputs/apk/debug/app-debug.apk
```

### Signed Release APK & Play Store AAB
1. Generate an upload keystore (keep outside Git):
   ```bash
   keytool -genkey -v -keystore my-upload-key.jks -keyalg RSA -keysize 2048 -validity 10000 -alias upload
   ```
2. Export environment variables (never commit passwords):
   ```bash
   export KEYSTORE_PATH="/path/to/my-upload-key.jks"
   export STORE_PASSWORD="your-store-password"
   export KEY_PASSWORD="your-key-password"
   ```
3. Build signed Release APK or AAB:
   ```bash
   ./gradlew :app:assembleRelease
   ./gradlew :app:bundleRelease
   ```
4. Register the release SHA-1 and SHA-256 fingerprints in the Firebase Console for `com.kiruu.rechargehub` so Google Sign-In works in release builds.

---

## 4. Generating Complete Source ZIP
```bash
git archive --format=zip --output=recharge-hub-source.zip HEAD
# Or excluding build caches:
zip -r recharge-hub-source.zip . -x ".gradle/*" "app/build/*" "build/*" ".git/*" "node_modules/*"
```
