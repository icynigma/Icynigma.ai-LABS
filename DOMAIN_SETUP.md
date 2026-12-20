# Connect `icynigma.co.za` to Firebase Hosting

Your WHOIS record confirms `icynigma.co.za` is registered with **Webspacebar** (`https://www.webspacebar.co.za`) and uses these nameservers:
- `ns1.named.co.za`
- `ns2.named.co.za`
- `directadmin.resolving.co.za`

Firebase project configured in this repo: **`gen-lang-client-0738775829`** (Hosting config saved in `firebase.json` and `.firebaserc`).

## Step 1 — Deploy the Web App to Firebase Hosting
Run from the workspace root (after authenticating with `firebase login`):
```bash
npm --prefix web-app install
npm --prefix web-app run build
firebase deploy --only hosting
```

## Step 2 — Add Custom Domain in Firebase Console
1. Open **Firebase Console → Project `gen-lang-client-0738775829` → Hosting**.
2. Click **Add custom domain**.
3. Enter `icynigma.co.za` and click **Continue**.
4. Copy the exact **TXT verification record** and **A record(s)** shown by Firebase Hosting (Firebase assigns project-specific IPs/verification values—always use the exact values displayed in your console).
5. Optionally add `www.icynigma.co.za` and set it to redirect to `icynigma.co.za`.

## Step 3 — Update DNS in Webspacebar / DirectAdmin
1. Sign in to your **Webspacebar** client portal (`webspacebar.co.za`) and open **DirectAdmin → Account Manager → DNS Management** for `icynigma.co.za`.
2. **Remove** any conflicting old `A` records for `@` / `icynigma.co.za` (such as previous `104.18.26.246` / `104.18.27.246` Manus entries) and old `www` `CNAME` entries (`cname.manus.space`).
3. **Add** the exact records Firebase Hosting gave you:
   - `TXT` record for `@` (`icynigma.co.za`) → Firebase verification string
   - `A` record(s) for `@` (`icynigma.co.za`) → Firebase Hosting IP address(es)
   - `A` or `CNAME` record for `www` → the target Firebase provides (if redirecting `www.icynigma.co.za`)
4. Save changes and click **Verify** in Firebase Hosting.

## Step 4 — SSL & Authorized Domain
- Firebase Hosting automatically provisions a free SSL certificate once DNS propagates (typically 15 minutes to 24 hours).
- If you use Google Sign-In / Firebase Auth on the web app, also add `icynigma.co.za` and `www.icynigma.co.za` under **Firebase Console → Authentication → Settings → Authorized domains**.
