# DERON cloud backend setup

## Database
Apply `supabase/migrations/20261223000100_deron_cloud_backend.sql` to the DERON Supabase project. The migration enables RLS for profiles, device tokens, notifications, workout history, progress, and translated exercise content.

## Admin account
1. In Supabase Authentication, create the admin user with the email address you control and a strong unique password.
2. Set the Edge Function secret `DERON_ADMIN_EMAIL` to that exact email address.
3. Sign in with that account from the DERON app's admin sign-in flow, then call the `deron-admin` function with `{"action":"bootstrap_admin"}` once. This promotes only the configured email. Do not put the admin password in source code or GitHub.
4. Admin controls are protected by Supabase Auth and the `profiles.role = 'admin'` check.

## Global maintenance and notifications
- Call `deron-admin` with `{"action":"maintenance","enabled":true,"message":{"en":"Maintenance","so":"Dayactir","ar":"صيانة"}}` to enable maintenance mode.
- Use `enabled:false` to reopen the app.
- Call `deron-admin` with `{"action":"broadcast","title":{"en":"DERON","so":"DERON","ar":"DERON"},"body":{"en":"New update","so":"Cusboonaysiin cusub","ar":"تحديث جديد"}}` to store an in-app global notification and send device push notifications when Firebase is configured.
- A targeted notification can include `"user_id":"<auth-user-uuid>"`.

## Firebase push setup
Create a Firebase project, register the Android package `com.deron.fitness`, enable Firebase Cloud Messaging, and store the service account JSON as the Supabase Edge Function secret `FIREBASE_SERVICE_ACCOUNT_JSON`. Never commit this secret. The Android client must also register FCM tokens in `public.user_devices`. Push delivery cannot work until the Android FCM SDK/token registration and this secret are configured.

## App integration status
This backend migration and admin Edge Function are the server foundation. The current Android branch still uses local SQLite and does not yet include Supabase sign-in, FCM token registration, live maintenance polling, or the full Somali/Arabic/English translation catalog. Those client features must be implemented and device-tested before describing the product as fully connected.
