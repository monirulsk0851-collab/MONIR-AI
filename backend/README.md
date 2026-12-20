# MONIR AI secure AI backend (Cloudflare Workers)

This backend keeps the Gemini API key on the server. Never put the key in the Android app or commit it to Git.

## Deploy

1. Create a Cloudflare account and a new Worker.
2. Paste the contents of `worker.js` into the Worker editor and deploy.
3. In Worker Settings → Variables and Secrets, add a secret named `GEMINI_API_KEY` with your key from Google AI Studio.
4. Optionally add a variable `GEMINI_MODEL` if you want to select a model supported by your API key/project. Default: `gemini-3.8-flash` (verify model availability for your Google AI project before production use).
5. Copy the Worker HTTPS URL.
6. Install the MONIR AI APK, tap the gear button, and save the Worker URL. The app appends `/chat`.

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
