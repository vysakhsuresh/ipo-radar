# Allotment check

IPO Radar now aims to be the easiest place in India to find out whether you got
shares in an IPO. It does not look the result up for you. Registrars put a check on
their result pages that only a person can pass, and the app respects it. What the app
does is remove every other step: finding the right registrar, finding its page,
picking the IPO from a long list, choosing "PAN" and typing it. You tap Submit and do
the captcha.

## What was built

**The check (in the app).** "Check if you got shares" appears on IPO cards and IPO
pages from the last bidding day until a week after listing, on the Today card, and on
the Allotment screen. It opens the registrar's own result page in a second WebView,
under a small header drawn by the app. The header shows:

- the IPO and the registrar, with tap-to-explain on "registrar";
- live steps such as "IPO picked", "PAN filled" and "Tap Submit…";
- shortcuts: Copy name, the PAN chip, and Open in browser.

After each page load, a fill script (`regFill` in `site/app.js`) does three things:

- selects the IPO when exactly one list entry matches;
- chooses "PAN" as the search type;
- types the saved PAN.

It never touches the captcha. The registrar page runs without the app's JavaScript
bridge, so the page cannot call into the app. The whole path from Today is "Check
result", then Submit plus the captcha.

**Registrar table.** `REGISTRARS` in `site/app.js` and `fetch/normalize.py` hold one
row per registrar: its page and form selectors. A parity test
(`test_registrar_tables_match`) keeps the two in step. The table covers KFintech,
MUFG Intime, Bigshare, Skyline, Cameo, Maashitla, Purva, Integrated Registry and MAS
Services. Kosmic and Beetal are listed with no page, because their old pages are
dead.

When the registrar is unknown, the check opens the exchange the IPO is listed on:

- **NSE:** the app passes the trading symbol, because NSE lists IPOs by symbol.
- **BSE:** the app clicks "Equity" first, because BSE's list stays empty until you do.

The Chittorgarh fetch now visits the pages of IPOs close to allotment first, so the
registrar is known by result day.

**PAN, opt-in only.** The app offers to remember your PAN once, in one line of the
check header. If you say yes, the PAN is stored like this:

- encrypted with AES-256-GCM under an Android Keystore key (`PanVault.kt`, no new library);
- in its own preferences file, which the backup rules leave out;
- shown to the page only as "saved" plus the last four characters.

"Forget my PAN" is on the Allotment screen. The PAN never goes to a server and never
appears on the share picture.

**"I applied".** A tick on IPO cards records that you applied. The tick drives several
things:

- **Today card ("Your applications"):** your IPOs grouped by result day. Once a
  result is out you get one-tap buttons: Got shares, Got fewer or Got none. "Got
  fewer" asks how many shares you got.
- **IPO page:** "Did you get shares?" moves to the top once the result is out. If you
  recorded a result, it shows that result with a Change link.
- **Planner:** this month's expected allotments next to your actual ones.

**Result-day reminder.** It is off until you tap "Remind me" on the Today card. Then
WorkManager runs a separate job at 19:00 IST, when registrars have usually published.
The job posts "Allotment for X is out today, tap to check", and the notification opens
the check directly. It cancels itself when you have no applied IPOs. The 09:00
watchlist job is unchanged.

**Allotment screen.** You reach it from Today and from More. It has:

- a search box that tells you an IPO's registrar and its result day;
- every registrar's page, with its web address so you can see it is the real site;
- the two exchange pages, each saying which IPOs it covers;
- your recent checks;
- your saved PAN with "Forget my PAN".

**Share card.** "I got shares in…" shows the IPO name, the odds of the share lottery
and two facts. It never shows a PAN or an application number.

**Language and documents.**

- Every new string has Hindi.
- New terms (registrar, PAN, captcha, demat) are in the TERMS glossary with
  tap-to-explain.
- PRIVACY.md now describes the check and the PAN storage.
- README describes the feature.

## Ten faults fixed across the cycles

Taken from the commit messages, v2 to v9. The full lists are in `git log`.

1. **Offline showed a raw error page (v3).** With no network, the header showed the
   normal steps over WebView's raw "Webpage not available" page. Late progress ticks
   then reset it to "Opening… 70%" with no way to retry. Now: an honest error message
   and a "Try again" that works.
2. **"Got some" recorded a full allotment (v5).** With one account, "Some" was saved
   as a full allotment. It is now "Got fewer", which asks how many shares you got.
3. **The reminder came too early, and without asking (v4, v7).** It fired at 09:00,
   but results come out in the evening. The first "I applied" also switched
   notifications on silently, against the privacy policy. It now runs at 19:00 and
   only after you tap "Remind me".
4. **The privacy policy was out of date (v7).** It said the app's only network use
   was GitHub, and it did not mention the registrar pages or the PAN.
5. **Hindi was missing (v5).** About 155 new strings stayed in English in Hindi mode.
6. **The header pushed the form off-screen (v2).** On the first check it took a third
   of the screen, so the registrar's form and captcha were below the fold.
7. **Unknown registrars went to the wrong exchange (v8).** Every one went to BSE, so
   an NSE-only SME IPO showed "Not in their list". NSE also never matched anything,
   because it lists IPOs by trading symbol.
8. **BSE's form never filled (v8).** Its IPO list stays empty until "Equity" is
   chosen, and the PAN selector was wrong.
9. **Skyline did not match or remember its pick (v8).** It did not match "Ecofuel" to
   "ECO FUEL", and it went back to "Pick…" after loading its second page.
10. **The header asked for a code that was not there (v9).** It told people to "type
    the code in the picture" on pages that show none (MUFG, NSE). The BSE header also
    never mentioned the application number its form needs.

Also fixed along the way:

- the More → Display rows ran 59 px past the right edge at 360 px (pre-existing);
- the check spinner ignored reduced motion;
- the shared search box had no keyboard focus ring (cycle 10).

## What the emulator showed

Setup: Android emulator (AVD `deja_test`, 411 dp wide), debug build, driven over
WebView DevTools. Screenshots were taken in light and dark, in English and Hindi.

- **MUFG Intime (Anjali Labtech):** the live page opened under the header. The app
  selected "Anjali Labtech Limited - IPO", chose PAN and typed it. The header read
  "IPO picked · PAN filled · Tap Submit; type the code in the picture if it asks".
- **Bigshare (Neptune Holidays):** "NEPTUNE HOLIDAYS LIMITED" was selected and the
  PAN typed.
- **NSE (Ecofuel Systems):** the app picked "ECOFUEL", typed the PAN and scrolled to
  the form.
- **Offline:** an honest message appeared, and "Try again" worked once the network
  was back.
- **Reminder:** I forced the WorkManager job to run. It posted "Allotment result day
  / Allotment for Neptune Holidays is out today, tap to check". Tapping it opened the
  check (or the Allotment screen, for an IPO the app doesn't know). The deep link
  works too.
- **PAN storage:** reading the app's data with `run-as` showed only ciphertext in
  `ipo-radar-pan.xml`. The plain PAN appears nowhere in the app's data, and "Forget my
  PAN" empties the file.
- **"Remind me":** the alert setting was off before the tap and on after it.
- **Screens:** Today card, IPO page, Allotment screen, outcome sheets, the record
  sheet, the Planner month card and the share card were all checked. Text fits at
  411 dp, and Playwright at 360, 400 and 1280 px found no console errors and no
  horizontal overflow in any cycle from v2 on.

A live fill probe with Playwright and a fake PAN (nothing submitted) gave these
results:

| Registrar | IPO list | PAN |
|---|---|---|
| MUFG | selected | typed |
| Bigshare | selected | typed |
| Purva | selected | typed |
| Skyline | selected in one run; in the last run the list was still empty when the probe read it (the page fills it late, and the app keeps retrying) | typed |
| Maashitla | no match for the fake IPO name, as expected | typed |
| KFintech | custom drop-down, not a plain list; the header asks you to pick | typed |

## What could not be verified, and why

- **BSE in the app.** The emulator crashed three times (segfault, exit 139) while
  BSE's page was loaded, even with software rendering. I verified BSE's form fields
  with Playwright on the desktop instead. On a real phone it has not been tried.
- **WebView storage after those crashes.** After the crashes, the emulator's WebView
  storage stopped saving anything new. After clearing the app's data, ticks survived
  a force-stop as they should. So this looks like damage from the crash, not an app
  bug. Still, it is worth watching for on real phones.
- **Cameo, Integrated Registry and MAS Services.** Cameo timed out from here. The
  other two have no form the script could find headlessly. The app opens their pages
  and tells you what to pick, but auto-fill is unverified.
- **The 19:00 timing on a real day.** I forced the job to run instead of waiting for
  19:00. The data had no IPO whose result day was today, so the notification was
  tested with a planted entry.
- **Submitting a real check.** Never done: it needs a real PAN and a real captcha, by
  design.
- **The release build on a device.** `bundleRelease` builds, but only the debug APK
  was installed and tried.

## Next steps

1. Bump to versionCode 5 and ship: the allotment work is not yet in a release.
2. KFintech: select the IPO in its custom drop-down. This is the biggest registrar,
   and today you still pick the IPO by hand there.
3. Try the BSE check on a real phone.
4. Run a data refresh so every closed IPO gets its registrar before result day.
5. Pre-existing, outside this work: the IPOs list still shows an "Apply" verdict pill
   on IPOs whose bidding has closed.
