# Google Play listing (as sent for review on 1 January 2027)

Package: `com.layerbit.iporadar` · versionName 1.0.2 (versionCode 5) · min Android 8.0 (API 26), target API 36.

## App name

IPO Radar: Indian IPO Tracker

## Short description (≤ 80 characters)

```
Indian IPO dates, demand, listing odds and allotment check. Not advice.
```
(71 characters)

## Full description (≤ 4000 characters)

```
IPO Radar shows every Indian IPO, mainboard and SME, in plain words, so anyone can understand it in a minute.

For each IPO you see:
• Bidding, allotment, refund and listing dates
• Where it stands: open, result awaited, result out or listed
• How many times over people have bid (retail, HNI, QIB)
• The chance that the share ends listing day above its issue price
• A likely gain range: a bad case, a likely case and a good case
• Your real odds of getting shares in the retail lottery
• What you would actually make after brokerage, charges and tax
• A simple label: Apply, Leaning yes, 50-50, Avoid or Too early, with the reasons behind it

Did you get shares?
Tick the IPOs you applied for. On result day the app opens the right registrar's own page, picks the IPO in its list and, if you choose, types your PAN. You do the picture code and tap Submit. Your PAN is optional, encrypted on your phone and never sent to us.

Honest by design
The model has been checked against about 1,000 past Indian listings. The Track record screen shows how often its labels were right, and every new call is saved before listing and never edited.

Planner
How much money and how many family demat accounts would IPOs need to reach a monthly goal? The planner does the maths, including the months with no allotment.

More
• Watchlist and optional reminders (bidding opens, last day, allotment, listing)
• Home-screen widget
• My IPOs: record what you applied for and see your real results
• English and Hindi, adjustable text size, light and dark mode
• Works offline with the last saved data

Private
No account, no ads, no tracking. The app only downloads public data files; your watchlist and settings stay on your phone.

Important
IPO Radar gives information and statistical estimates only. It is not investment advice or a recommendation to buy or sell any security. It offers no trading, broking or financial service and is not affiliated with SEBI, NSE, BSE or any broker. Estimates can be wrong. Read the offer document and consult a SEBI-registered adviser before investing.
```

## What's new in 1.0.2 (≤ 500 characters)

```
• Check if you got shares, inside the app: the right registrar page opens with your IPO already picked
• Mark the IPOs you applied for and get a reminder on result day
• Clearer statuses: Result awaited, Result out, Listed
• A progress line on every IPO
• Listed IPOs no longer show up as upcoming
• No more "Apply" label once bidding has closed
• A notice explains why grey-market premium is gone, with a link if you still want it
• Everything stays free
```

## Category and tags

- **Category:** Finance
- **Tags (pick up to 5):** Stocks & trading information, Investing, Finance news, Market data

## Contact details

- Website: the project's GitHub page
- Email: ceo@layerbit.co.in
- Privacy policy URL: https://github.com/vysakhsuresh/ipo-radar/blob/main/PRIVACY.md

## Data safety form

| Question | Answer |
|---|---|
| Does your app collect or share any of the required user data types? | **No** |
| Is all of the user data collected by your app encrypted in transit? | Not applicable (no user data collected). All network traffic is HTTPS; cleartext is blocked. |
| Do you provide a way for users to request that their data is deleted? | Not applicable (nothing is collected; uninstalling or clearing storage removes all on-device data). |
| Data shared with third parties | None |
| Account creation | None |

Notes for the reviewer: the app downloads public JSON files from `raw.githubusercontent.com` with plain GET requests that carry no identifiers. Watchlist, alert settings and planner inputs stay in app-private storage on the device. Notifications are generated locally by WorkManager jobs; there is no push service, analytics SDK or ads SDK.

The allotment check opens the registrar's (or exchange's) own public page in a WebView when the person taps "Check result". If they chose to save their PAN, it is kept on the device (AES-256-GCM, Android Keystore) and typed into that page for them; they submit it themselves. It is never sent to the developer, and the page has no bridge into the app.

## Content rating (IARC questionnaire)

- Category: **Utility, productivity, communication or other** (reference / information app)
- Violence, sexual content, profanity, drugs, gambling: **No** to all
- Simulated gambling: **No** (the app shows statistical estimates for real IPOs; it involves no wagering, currency or rewards)
- User-generated content / user interaction / sharing location: **No**
- Purchases / digital goods: **No**
- Expected rating: Everyone / PEGI 3 / IARC 3+

## Financial features declaration

Play Console → App content → Financial features:

- Select **"My app doesn't provide any financial features"**, or, if the form requires a choice for information apps, the closest option describing *financial information / stock market data*.
- The app **does not** offer: personal loans, earned-wage access, banking, payments, crypto, trading or brokerage, insurance, or investment advisory services.
- It **only displays information** (public IPO data and model estimates) with a clear "not investment advice" notice on the listing and in the app.

## Ads

Contains ads: **No**.

## Target audience

18 and over (finance information). Not designed for children.

## Permissions to explain if asked

| Permission | Why |
|---|---|
| INTERNET, ACCESS_NETWORK_STATE | Download the public data files; show an offline badge; run background refresh only when online |
| POST_NOTIFICATIONS | Optional watchlist / verdict / new-data alerts, asked only when the person turns one on |
| RECEIVE_BOOT_COMPLETED, WAKE_LOCK (added by WorkManager) | Keep the person's chosen refresh / reminder schedule across reboots |

## Release checklist

1. Create `keystore.properties` (storeFile, storePassword, keyAlias, keyPassword) next to `settings.gradle.kts`; never commit it.
2. `./gradlew bundleRelease` → `app/build/outputs/bundle/release/app-release.aab`.
3. Enrol in Play App Signing; upload the AAB.
4. Upload `app/build/outputs/mapping/release/mapping.txt` if Play does not pick it up from the bundle.
5. Screenshots and banner: `docs/store/2027-01/` (`1.png` to `7.png`, `feature.png`). Sent for review on 1 January 2027, with all images and the icon labelled as AI-made. The older images in `docs/store/` are no longer used (the old banner says "GMP").

## How the January 2027 images were made

Real app pages with real data, captured in a browser at phone size, then placed in `comp.html` / `fg.html` by `make.py <work folder> <this folder>`. The work folder needs `shot/` (built from 1 January 2027 data) and `shot/old/` (built from data commit `9ca7881`, 29 December, when five IPOs were open). Six undated duplicates of IPOs that had already listed were removed from the older data; the pipeline fix is `2dc8a41`. The images were made with Claude, so label them as AI-made if Play Console asks.
