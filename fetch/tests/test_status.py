"""Every IPO appears once, under the status its real dates give (bugs seen in the live data of 2026-12-31)."""
from __future__ import annotations

import json
from datetime import date

from fetch import normalize as nz
from fetch import run
from fetch.sources import chittorgarh as cg

TODAY = date(2027, 1, 1)
CG = "https://www.chittorgarh.com/ipo/"
IG = "https://www.investorgain.com/gmp/"


def go(tmp_path, pool, sources, hist=(), today=TODAY):
    (tmp_path / "ipos.json").write_text(json.dumps({"generated_at": "x", "ipos": pool}), encoding="utf-8")
    (tmp_path / "history.json").write_text(json.dumps({"rows": list(hist)}), encoding="utf-8")
    s = run.refresh(str(tmp_path), today, sources=[(n, lambda h, t, r=r: [dict(x) for x in r]) for n, r in sources.items()],
                    market_fn=lambda h, t: {"nifty": 1})
    return json.loads((tmp_path / "ipos.json").read_text(encoding="utf-8"))["ipos"], s


SWARA = {"name": "Swara Baby Products Limited", "symbol": "SWARA", "open_date": "2026-12-02", "close_date": "2026-12-04",
         "listing_date": "2026-12-09", "issue_price": 111, "lot_size": 100, "listing": {"close": 107.2}}
GHOST = {"id": "swara-baby-products-2027", "name": "Swara Baby Products Ltd.", "status": "upcoming", "board": "mainboard",
         "open_date": "2027-03-06", "ipo_url": CG + "swara-baby-products-ipo/3186/"}


def test_placeholder_opening_date_never_makes_a_second_upcoming_copy(tmp_path):
    real = dict(SWARA, id="swara-baby-products-2026", board="mainboard", status="listed", ipo_url=GHOST["ipo_url"])
    rows, _ = go(tmp_path, [real, GHOST], {"nse": [SWARA]})
    assert len(rows) == 1
    assert rows[0]["status"] == "listed" and rows[0]["open_date"] == "2026-12-02" and rows[0]["id"] == "swara-baby-products-2026"
    assert rows[0]["aliases"] == ["swara-baby-products-2027"]
    # and the site repeating the placeholder does not bring it back, whatever its rank
    ph = {"name": "Swara Baby Products Ltd.", "open_date": "2027-03-06", "ipo_url": GHOST["ipo_url"]}
    rows, _ = go(tmp_path, [real], {"chittorgarh": [ph]})
    assert len(rows) == 1 and rows[0]["status"] == "listed" and rows[0]["open_date"] == "2026-12-02"


def test_listing_date_before_close_is_ignored_and_copies_merge(tmp_path):
    base = {"open_date": "2026-12-28", "close_date": "2026-12-30", "board": "mainboard", "issue_price": 100, "lot_size": 10}
    a = dict(base, id="transline-technologies-2026", name="Transline Technologies Limited", symbol="TRANSLINE", listing_date="2026-12-29", status="listed")
    b = dict(base, id="transline-technologies-2027", name="Transline Technologies Ltd.", listing_date="2027-01-04", status="closed")
    for pool in ([a, b], [b, a]):
        rows, _ = go(tmp_path, pool, {"nse": [{k: v for k, v in a.items() if k not in ("id", "status", "listing_date")}]})
        assert [(r["status"], r["listing_date"]) for r in rows] == [("closed", "2027-01-04")]
    # a real listing price is stronger than the date rule
    assert nz.drop_impossible_listing({"close_date": "2026-12-30", "listing_date": "2026-12-29", "listing": {"gain_pct": 3}})["listing_date"]


def test_same_ipo_under_spelling_and_trade_names():
    d = {"open_date": "2026-12-21", "close_date": "2026-12-23"}
    assert nz.same_issue(dict(d, name="Eco Fuel Systems (India) Limited"), dict(d, name="Ecofuel Systems (India) Ltd."))
    oyo = {"open_date": "2026-12-11", "close_date": "2026-12-15", "issue_price": 13.0}
    assert nz.same_issue(dict(oyo, name="OYO", gmp_url=IG + "oyo-ipo/2095/"), dict(oyo, name="Oravel Stays Limited", ipo_url=CG + "oyo-ipo/2843/"))
    # two unrelated issues that merely share dates and price stay apart
    assert not nz.same_issue(dict(oyo, name="Alpha Foods", ipo_url=CG + "alpha-foods-ipo/1/"), dict(oyo, name="Beta Steel", gmp_url=IG + "beta-steel-ipo/1/"))


def test_listing_known_to_history_reaches_the_pipeline(tmp_path):
    row = {"id": "national-stock-exchange-of-india-2026", "name": "National Stock Exchange of India Limited", "symbol": "NSE", "board": "mainboard",
           "open_date": "2026-09-17", "close_date": "2026-09-21", "issue_price": 1785, "lot_size": 8, "status": "closed"}
    hist = dict(row, status="listed", listing_date="2026-09-24", listing={"open": 1800, "close": 1818, "gain_pct": 1.85})
    rows, s = go(tmp_path, [row], {"nse": [{k: v for k, v in row.items() if k not in ("id", "status")}]}, hist=[hist])
    assert rows == [] and s["from_history"] == 1


def test_nothing_waits_for_listing_for_months_or_outlives_its_sources(tmp_path):
    old = {"id": "foo-steel-2026", "name": "Foo Steel", "board": "sme", "open_date": "2026-10-01", "close_date": "2026-10-05", "lot_size": 1, "issue_price": 9}
    pulled = {"id": "bar-foods-2027", "name": "Bar Foods", "board": "sme", "open_date": "2027-02-20", "last_seen": "2026-12-10"}
    fresh = {"id": "baz-motors-2027", "name": "Baz Motors", "board": "sme", "open_date": "2027-02-21"}
    other = [{"name": "Qux Labs", "open_date": "2027-01-05", "close_date": "2027-01-07"}]
    rows, _ = go(tmp_path, [old, pulled, fresh], {"nse": other, "chittorgarh": other})
    assert {r["id"] for r in rows} == {"baz-motors-2027", "qux-labs-2027"}
    assert next(r for r in rows if r["id"] == "baz-motors-2027")["last_seen"] == "2027-01-01"
    # while a list source is down, silence proves nothing
    rows, _ = go(tmp_path, [pulled], {"nse": other, "chittorgarh": []})
    assert "bar-foods-2027" in {r["id"] for r in rows}


def test_2027_holidays_move_the_estimated_timeline():
    row = nz.fill_timeline({"close_date": "2027-01-25"})
    assert row["allotment_date"] == "2027-01-27" and row["refund_date"] == "2027-01-28" and row["timeline_estimated"]


def test_january_also_reads_last_years_list(monkeypatch):
    asked = []
    monkeypatch.setattr(cg, "api_tables", lambda http, rep, board, y, m, max_pages=1: (asked.append((board, y, m, max_pages)), ([], "u"))[1])
    monkeypatch.setattr(cg, "html_with_tables", lambda http, url: None)

    class H:
        class prov:
            add = staticmethod(lambda *a, **k: None)
    cg.fetch(H(), TODAY, with_subscription=False, with_pages=False)
    assert ("mainboard", 2026, 12, cg.LAST_YEAR_PAGES) in asked and ("sme", 2026, 12, cg.LAST_YEAR_PAGES) in asked
    asked.clear()
    cg.fetch(H(), date(2026, 6, 1), with_subscription=False, with_pages=False)
    assert all(y == 2026 and m == 6 for _b, y, m, _p in asked)


def test_a_published_id_survives_a_new_spelling(tmp_path):
    row = {"id": "oravel-stays-2026", "name": "Oravel Stays Limited", "symbol": "PRISMOYO", "board": "mainboard", "open_date": "2026-12-11",
           "close_date": "2026-12-15", "listing_date": "2026-12-18", "issue_price": 13, "lot_size": 1153, "status": "listed"}
    new = {"name": "Oravel Stays Ltd. (Oravel Stays OYO)", "symbol": "PRISMOYO", "open_date": "2026-12-11", "close_date": "2026-12-15"}
    rows, _ = go(tmp_path, [row], {"chittorgarh": [new]})
    assert [r["id"] for r in rows] == ["oravel-stays-2026"]


def test_id_does_not_change_when_listing_falls_in_the_next_year(tmp_path):
    row = {"id": "oswal-cables-2026", "name": "Oswal Cables Limited", "symbol": "OSWALCABLE", "board": "mainboard", "open_date": "2026-12-28",
           "close_date": "2026-12-30", "listing_date": "2027-01-04", "issue_price": 50, "lot_size": 100, "status": "closed"}
    src = {k: v for k, v in row.items() if k not in ("id", "status")}
    rows, _ = go(tmp_path, [row], {"chittorgarh": [src]})
    assert [r["id"] for r in rows] == ["oswal-cables-2026"]


def test_investorgain_report_without_a_premium_column_still_gives_price_lot_and_dates():
    from fetch.sources import investorgain as ig
    from fetch.sources.htmltable import table_from_records
    rec = {"~ipo_category1": "SME", "Name": '<a href="/ipo/nexa-defence-ipo/2439/" title="Nexa Defence">Nexa Defence</a> <span class="badge">NSE SME</span>',
           "Rating": "", "Sub": "-", "Price (₹)": "125", "IPO Size": "&#8377;42.05 Cr", "Lot": "1000", "Open": "7-Jan", "Close": "11-Jan",
           "BoA Dt": "12-Jan", "Listing": "14-Jan", "Updated-On": "1-Jan 15:57", "~id": 2439}
    r = ig.parse_live_gmp_tables([table_from_records([rec])], "u", TODAY)[0]
    assert r["name"] == "Nexa Defence" and r["board"] == "sme" and r["lot_size"] == 1000 and r["price_band_high"] == 125
    assert (r["open_date"], r["close_date"], r["listing_date"]) == ("2027-01-07", "2027-01-11", "2027-01-14")
    assert "gmp" not in r and "subscription" not in r


def test_a_retired_source_leaves_the_status_list():
    prev = {"nse": {"ok": True, "last_ok_at": "x", "rows": 1}, "ipowatch": {"ok": False, "last_ok_at": "2026-12-23", "rows": 0}}
    assert set(run.update_source_status(prev, {"nse": {"ok": True, "rows": 3}}, "now")) == {"nse"}
