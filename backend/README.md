# MONIR AI secure AI backend (Cloudflare Workers)

This backend keeps the Gemini API key on the server. Never put the key in the Android app or commit it to Git.

## Deploy (automated through GitHub Actions)

The repository includes `wrangler.toml` and `.github/workflows/deploy-backend.yml`. To enable deployment:

1. Create a Gemini API key in [Google AI Studio](https://aistudio.google.com/app/apikey). Keep it private.
2. Create a Cloudflare API token with **Workers Scripts: Edit** permission for the correct account. Do not use a Global API Key.
3. In Cloudflare Dashboard, copy the Account ID from the account overview.
4. In GitHub, open this repository → Settings → Secrets and variables → Actions → New repository secret. Add these three repository secrets:
   - `CLOUDFLARE_API_TOKEN` — the Cloudflare API token.
   - `CLOUDFLARE_ACCOUNT_ID` — the Cloudflare Account ID.
   - `GEMINI_API_KEY` — the Google AI Studio API key.
5. Open Actions → **Deploy MONIR AI Backend** → Run workflow. The workflow deploys the Worker and sets the Gemini key as a Worker secret.
6. The Worker URL will be `https://monir-ai-backend.<your-cloudflare-subdomain>.workers.dev`.
7. Install the latest MONIR AI APK, tap ⚙, and save that HTTPS Worker URL. The app automatically appends `/chat`.

Never paste any API key or Cloudflare token into chat, source files, commits, or screenshots. The deployment workflow requires the three GitHub secrets above; it cannot deploy until they exist.

## API

POST `/chat`

```json
{"message":"নমস্কার"}
```

Response:

```json
{"reply":"নমস্কার! কীভাবে সাহায্য করতে পারি?"}
```

## Security notes

- The Android app sends requests only to an HTTPS backend URL.
- The provider API key is read from the Worker secret, not from the app.
- The Android client sends up to 10 recent chat turns so the assistant can follow conversation context. The Worker validates message length and ignores unsupported history roles.\n- This starter endpoint does not yet include user authentication or per-user rate limiting. Before public release, add Cloudflare rate limiting, authentication, abuse monitoring, privacy disclosures, and account-level quotas. Keep the Worker URL private until those protections are in place. Configure CORS to your actual app/site origins if you later add a web client.
