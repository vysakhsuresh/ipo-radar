# IPO Radar

An Android app (a Layerbit tool) that lists every Indian IPO in the pipeline (mainboard and SME) and, for each one, estimates:

* the **chance it closes above its issue price on listing day**,
* the **likely gain range** (P10 to P90, not a single number),
* your **odds of actually being allotted shares** under SEBI's retail lottery,
* what **one application is worth** after brokerage, STT, exchange charges, GST, DP charges and short-term capital gains tax,
* a plain **verdict** (Apply / Lean apply / Coin flip / Avoid / Too early) with the warnings that should stop a gamble,

plus a planner that answers the question that started this project: *can listing gains make ₹25,000 a month, and with how much capital and how many accounts?*

The screen is a single HTML page with the data inlined, bundled into the APK so it works with no network; the app refreshes the data from this repository on launch and on pull-to-refresh. Nothing is sent anywhere; planner inputs stay on the phone.

## The Android app

```
./gradlew assembleDebug          # builds the page into app assets first, then the APK
# → app/build/outputs/apk/debug/app-debug.apk
```

Needs JDK 21 (Gradle 8.13 does not run on Java 25), the Android SDK (compileSdk/targetSdk 36) and python3 on the PATH (the `buildWeb` Gradle task runs `tools/build_site.py`). `./gradlew bundleRelease` produces the Play Store AAB (R8 + resource shrinking), signed when `keystore.properties` (never committed) is present. The `android` workflow builds the debug APK and the unsigned AAB on every push. Play listing draft: `docs/play-listing.md`; privacy policy: `PRIVACY.md`.

How it works: `MainActivity` is a WebView served from the bundled `assets/www` (built from `site/`), with pull-to-refresh. On launch and on pull-down it downloads `data/scored.json`, `model/params.json`, `data/history.json` and (optional) `data/track_record.json` from this repository's `main` branch, swaps them in atomically, and hands them to the page through `window.ipoRadarLoad` only when the content changed; the page keeps its screen, filters and scroll. A home-screen widget lists open IPOs with their labels, and opt-in local notifications cover watchlist dates (bidding opens, last day, allotment, listing) and label changes. **Checking allotment** opens the IPO's registrar page (or BSE/NSE when the registrar is unknown) in a second WebView under a header the page draws; after each load a small script from `REGISTRARS` in `site/app.js` (mirrored in `fetch/normalize.py`, kept equal by `model/tests/test_parity.py`) picks the IPO and, if the person opted in, types their PAN. The captcha is always typed by the person; no lookup is ever made from a server. The PAN is encrypted with an Android Keystore key (`PanVault.kt`) in its own prefs file outside backup. IPOs marked "I applied" get one evening notification on result day that opens straight into the check. Details: `ALLOTMENT.md`. The bridge the page uses (`window.IpoNative`) is documented at the top of `MainActivity.kt`. The `refresh` workflow is the app's data feed.

The page (`site/app.js`) has five screens: Today, IPOs (with a full page per IPO), Planner, Track record and More (My IPOs record, display, alerts, glossary, method, data quality, help). Every string goes through `t()`; Hindi translations live in the `HI` table near the end of the file.

## How it is honest

* **GMP is one input, not the answer.** Since mid-December 2026 the sites this project reads no longer publish it (SEBI advisories of 23 Nov and 16 Dec 2026), so new issues are scored on demand, size, board and market mood; older rows keep their quotes. The grey market premium is an unofficial dealer quote. It is clipped, trended, and combined with subscription figures, board, issue size and market momentum.
* **Probabilities are calibrated, or say they are not.** Until `data/history.json` holds 120 listings with outcomes, the model runs on *documented prior weights* (`model/prior.py`) and the page says so in orange. After that, every refresh fits a ridge-penalised logistic regression shrunk toward those priors and reports **out-of-sample** AUC, Brier score and a reliability diagram (5-fold cross-validation).
* **Allotment is a lottery and the page does the arithmetic.** When retail is oversubscribed, every applicant gets at most one minimum lot by computerised lottery, so the chance is roughly 1 ÷ (retail times subscribed) whether you bid one lot or ten. Expected value = that chance × net profit on one lot.
* **Costs are real.** Defaults match a discount broker's delivery sell (0.1% STT, exchange and SEBI charges, GST, ₹15.34 DP charge) and 20% STCG plus cess; change the preset to your broker.
* **Every number has a source.** `data/ipos.json` carries the URLs each row was built from and `sources` logs what the last refresh fetched.
* **Predictions are on the record.** When bidding closes, the score is written to `data/predictions.json` and never edited; `data/track_record.json` then compares each locked call with how the IPO actually listed.

## Icon

`site/icons/icon.svg` is the app mark (a radar sweep catching a gold blip on deep navy, matching the Android launcher icon); the PNG sizes next to it are rendered from it and the build copies them to `dist/icons/` for the favicon, the Apple touch icon and the web manifest, so the hosted site can be installed to a phone home screen.

## Layout

```
app/                 Android app: WebView shell, pull-to-refresh, online data refresh, launcher icons
site/index.html      page markup and styles (fragment: no <html>/<head>; the build wraps it)
site/app.js          page logic: table, detail rows, what-if, planner, charts
site/score.js        the scoring model in JS (mirrors model/*.py; parity-tested)
model/features.py    feature engineering              model/rules.py    allotment odds, costs, SEBI limits
model/score.py       scoring + verdict rules          model/calibrate.py fits params.json from history
model/track.py       prediction ledger + track record model/health.py   data health checks
model/fit.py         numpy logistic/ridge + metrics   model/prior.py    documented prior weights
model/tests/         parity (JS vs Python), rules
fetch/               live-data fetchers (NSE, Chittorgarh, Investorgain, market) + history builder
tools/ingest_research.py   merges hand-researched rows into the canonical files
tools/build_site.py        inlines data + scripts → dist/index.html (Pages) and dist/artifact.html
data/ipos.json       current pipeline   data/history.json  listed IPOs with outcomes (append-only)
data/scored.json     pipeline + scores  model/params.json  fitted (or prior) model
.github/workflows/refresh.yml   scheduled fetch → calibrate → score → commit (the app's data feed)
.github/workflows/android.yml   builds the debug APK and attaches it to the run
```

## Run it

```bash
pip install -r requirements.txt
python -m model.calibrate            # writes model/params.json (prior until 120 listings)
python -m model.score                # writes data/scored.json (with the health block)
python -m model.track                # locks closed IPOs into data/predictions.json, writes data/track_record.json
python tools/build_site.py --out dist
python -m pytest -q model/tests fetch/tests
open dist/index.html                 # or serve dist/ anywhere
```

Live refresh (needs open internet, which GitHub Actions has):

```bash
python -m fetch.run --out data                        # current pipeline, GMP, subscription, market
python -m fetch.history --years 2024 2025 2026        # calibration rows: trackers + IPO pages + GMP series (slow, cached)
```

## Data feed setup

Settings → Actions → General → Workflow permissions: **Read and write**, then run the `refresh` workflow once from the Actions tab. Afterwards it runs four times a day on trading days and commits the refreshed data the app downloads.

## Open data

Every refresh publishes the data behind the page as plain JSON. On GitHub Pages (once Pages is enabled with "GitHub Actions" as the source, the `pages` job in `refresh.yml` deploys `dist/`) the files sit next to the page; the same files are always in this repository under `data/` and `model/` (raw.githubusercontent.com works as an API too).

| Endpoint | What it is |
|---|---|
| `data/scored.json` | the live pipeline (upcoming, open, closed and the last 30 days of listings) with every score, plus `health` (data checks in plain English) and `source_status` |
| `data/ipos.json` | the same pipeline before scoring, with the provenance log (`sources`) of the last fetch |
| `data/history.json` | every listed IPO with its listing-day outcome and pre-listing inputs (the calibration set; append-only) |
| `data/predictions.json` | the prediction ledger: one row per IPO, locked when bidding closed and **never changed afterwards** (`lock_stage` `close` / `pre_listing`); `backfill` rows are hindsight scores of older listings, labelled as such |
| `data/track_record.json` | how those predictions did: hit rate of Apply/Lean calls, results by verdict, Brier score against a GMP-only baseline, calibration bins, how often the actual gain fell inside the P10–P90 range, split by board; `locked_only` holds the genuine (non-backfill) numbers |
| `data/params.json` | the fitted (or prior) model and its out-of-sample metrics (`model/params.json` in the repository) |

Per IPO, beyond the score inputs: `gmp.sources` (each site's latest quote; `gmp.rs` is the median of quotes no older than three days, `gmp.spread_rs` / `gmp.disagree` flag a split market), `registrar` with its allotment-status page, `allotment_date` / `refund_date` / `demat_date` (`timeline_estimated` when derived from SEBI's T+3 schedule), `fresh_issue_cr` / `ofs_cr`, `anchor` with lock-in dates, `face_value`, `about`, `symbol`, `aliases` (other ids the same IPO was known by), `board_basis` and, after listing, `post_listing` (`d1`, `w1`, `m1`, `m3`, `m6`: % over the issue price at those horizons). Field-by-field definitions: `data/SCHEMA.md`.

Debt, InvIT, REIT, rights and partly-paid lines from the exchange feeds are filtered out; only equity IPOs (mainboard and SME) are listed.

## Verdict rules

| Verdict | Rule |
|---|---|
| Apply | chance ≥ 75%, middle gain ≥ 5%, positive expected value, no warnings; mainboard only (an SME issue tops out at Lean apply) |
| Lean apply | chance ≥ 60% with at most one warning; or a strong GMP-only read before subscription data |
| Coin flip | 40–60%, or a stronger read pulled down by two or more warnings |
| Avoid | under 40% or negative expected value |
| Too early | only a GMP quote so far and it does not justify a lean; decide on the last bidding day |

Warnings: GMP ≤ 0 or < 5%; GMP falling sharply; retail or QIB under-subscribed at close; institution-only books (QIB ≥ 20x with HNI or retail < 2x); any SME issue (and SME < 10x); issues under ₹50 crore; GMP quote older than three days.

## Known limits

* Two inputs cannot be learned from the shipped history yet: history rows carry no market reading, so the Nifty term stays at its prior weight until `fetch/history.py` stamps one, and a missing GMP in a hand-researched row sometimes means "not captured" rather than "never quoted". The live fetcher removes both gaps.

* The grey market is unregulated and thin for small SME issues; a quoted ₹0 often means "nobody quotes it", which the code treats as *no quote*.
* The history that ships here (999 listings, Jan 2024 – Nov 2026, 302 mainboard and 695 SME) was rebuilt on 15 Nov 2026 by `fetch/history.py` from Chittorgarh's performance trackers (listing-day close), each IPO's Chittorgarh page, InvestorGain's dated GMP series and NSE's category-wise books. Chittorgarh shows only the total subscription for older issues and NSE prints no category multiples for SME books, so most SME rows carry a total only (the model then uses it for every category). 16 older hand-researched rows have a GMP whose date is not known (`gmp_date_unknown`).
* A listing-day market shock is in nobody's pre-listing numbers.
* Expected value is an average over many applications. Most months bring zero or one allotment; profits arrive in lumps.
