#!/usr/bin/env python3
"""Validate the checked-in HKO civil dates and regenerate the compact Java table."""
import csv
from datetime import date
from pathlib import Path

root = Path(__file__).resolve().parent.parent
with (root / "data/solar-terms-hko.csv").open(encoding="utf-8", newline="") as source:
    reader = csv.reader(source)
    header = next(reader)
    rows = list(reader)
assert len(header) == 25 and len(rows) == 200
lines = ["package com.smartian.v2.utils;", "",
         "/** Generated from HKO calendars. See README.md for sources and regeneration. */",
         "final class SolarTermData {", "    private SolarTermData() {}",
         "    static final String[] DAYS = {"]
for year, row in zip(range(1901, 2101), rows):
    assert len(row) == 25 and int(row[0]) == year
    days = list(map(int, row[1:]))
    dates = [date(year, term // 2 + 1, day) for term, day in enumerate(days)]
    assert dates == sorted(set(dates)), year
    encoded = "".join(f"{day:02}" for day in days)
    lines.append(f'        "{encoded}", // {year}')
lines.extend(["    };", "}", ""])
(root / "src/main/java/com/smartian/v2/utils/SolarTermData.java").write_text("\n".join(lines), encoding="utf-8")
print("Generated 200 years / 4,800 solar term dates")
