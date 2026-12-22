# DERON Store

Android shopping app with a FastAPI backend and Telegram OTP verification.

## Backend
Deploy the `backend` folder as a Render Web Service. Build command: `pip install -r requirements.txt`. Start command: `uvicorn main:app --host 0.0.0.0 --port $PORT`.

Set private environment variables on the server:
- `TELEGRAM_BOT_TOKEN`: token from BotFather.
- `DERON_ADMIN_KEY`: long random admin key.
- `DERON_SECRET`: separate long random session secret.

Never commit .env or put the bot token in the APK. In the APK, open Account and save your deployed HTTPS backend URL. Users must open https://t.me/Verify_code252bot and press START. Enter their numeric Telegram user ID to receive OTP.

## Features
Telegram-verified registration, login, catalogue, category filters, search, cart, checkout, order history, admin product creation, order management API, SQLite and PBKDF2 password hashing.

## Payment
Cash on delivery and manual transfer options are order preferences only. No payment processor is integrated. Verify payments manually.

## Production
Use persistent database storage, HTTPS, strong secrets, backups, and a proper admin panel before public launch. Debug APK is for testing, not Play Store release.