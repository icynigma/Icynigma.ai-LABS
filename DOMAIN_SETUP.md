# Domain Configuration Guide for `icynigma.co.za`

To connect your custom domain **`icynigma.co.za`** to your Icynigma.ai web deployment and Android app backend:

## 1. DNS Settings (Domain Registrar / Cloudflare / Route53)
Configure the following DNS records with your domain registrar:
- **A Record**: `@` -> `76.76.21.21` (or your hosting provider IP address)
- **CNAME Record**: `www` -> `icynigma.co.za` (or your deployment URL e.g. `ais-pre-hoblx3wafvkhb62bdu7yz7-775577789517.europe-west2.run.app`)

## 2. Firebase Console (Authentication & OAuth)
1. Go to the [Firebase Console](https://console.firebase.google.com/).
2. Select your project (`gen-lang-client-0738775829`).
3. Navigate to **Authentication** > **Settings** > **Authorized domains**.
4. Click **Add domain** and enter **`icynigma.co.za`**.

## 3. Web Hosting CNAME
A `CNAME` file containing `icynigma.co.za` has been added to `web-app/public/CNAME` for automated deployment builds (Vercel / GitHub Pages / Netlify).
