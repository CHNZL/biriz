#!/usr/bin/env python3
"""
BİRİZ GitHub Planlı Sürüm Yayınlayıcı.

İki modda çalışır:
1. `parse`: Kullanıcıdan gelen Türkiye saatini (veya açık saat dilimli ISO zamanını)
   doğrular ve UTC ISO biçimine çevirir.
   Örnek kabul edilen girişler (boş saat dilimi = Europe/Istanbul, UTC+3):
   - "2027-01-01 11:00"
   - "2027-01-01T11:00"
   - "01.01.2027 11:00"
   - "2027-01-01 11:00:00"
   - "2027-01-01T08:00:00Z"
   - "2027-01-01T11:00+03:00"

2. `publish`: GitHub deposundaki taslak (draft) sürümleri tarar;
   `<!-- biriz-publish-at:YYYY-MM-DDTHH:MM:SSZ -->` etiketi bulunan ve zamanı gelmiş
   sürümleri (Biriz.apk + version.json ekli olduğu doğrulandıktan sonra) otomatik
   olarak herkese yayınlar.
"""

from __future__ import annotations

import argparse
import datetime as dt
import json
import os
import re
import subprocess
import sys
from typing import Any

# Türkiye 2016'dan bu yana kalıcı UTC+3 kullanır (tzdata bağımlılığı gerektirmez).
TR_TZ = dt.timezone(dt.timedelta(hours=3), name="TRT")
UTC_TZ = dt.timezone.utc
PUBLISH_MARKER_RE = re.compile(
    r"<!--\s*biriz-publish-at:([0-9]{4}-[0-9]{2}-[0-9]{2}T[0-9]{2}:[0-9]{2}:[0-9]{2}Z)\s*-->",
    re.IGNORECASE,
)
REQUIRED_ASSETS = {"Biriz.apk", "version.json"}


def parse_publish_at(raw_value: str) -> dt.datetime | None:
    """Kullanıcı girişini UTC datetime nesnesine çevirir; boşsa None döner."""
    text = (raw_value or "").strip()
    if not text:
        return None

    # Açık saat dilimi içeren ISO-8601 (ör. ...Z veya ...+03:00)
    iso_candidate = text[:-1] + "+00:00" if text.endswith(("Z", "z")) else text
    if re.search(r"(Z|z|[+-]\d{2}:\d{2})$", text):
        try:
            parsed = dt.datetime.fromisoformat(iso_candidate)
            if parsed.tzinfo is None:
                parsed = parsed.replace(tzinfo=TR_TZ)
            return parsed.astimezone(UTC_TZ).replace(microsecond=0)
        except ValueError:
            pass

    # Saat dilimsiz yerel (Türkiye saati) biçimler
    normalized = re.sub(r"\s+", " ", text.replace("T", " "))
    formats = (
        "%Y-%m-%d %H:%M",
        "%Y-%m-%d %H:%M:%S",
        "%d.%m.%Y %H:%M",
        "%d.%m.%Y %H:%M:%S",
        "%d/%m/%Y %H:%M",
        "%d/%m/%Y %H:%M:%S",
    )
    for fmt in formats:
        try:
            naive = dt.datetime.strptime(normalized, fmt)
            return naive.replace(tzinfo=TR_TZ).astimezone(UTC_TZ).replace(microsecond=0)
        except ValueError:
            continue

    raise ValueError(
        f"Geçersiz yayın tarihi/saati: '{text}'. "
        "Örnek: '2027-01-01 11:00' veya '01.01.2027 11:00' (Türkiye saati)."
    )


def format_utc_iso(value: dt.datetime) -> str:
    return value.astimezone(UTC_TZ).replace(microsecond=0).strftime("%Y-%m-%dT%H:%M:%SZ")


def format_tr_label(value: dt.datetime) -> str:
    return value.astimezone(TR_TZ).strftime("%d.%m.%Y %H:%M") + " (TSİ)"


def extract_publish_marker(body: str) -> dt.datetime | None:
    if not body:
        return None
    match = PUBLISH_MARKER_RE.search(body)
    if not match:
        return None
    try:
        return dt.datetime.strptime(match.group(1), "%Y-%m-%dT%H:%M:%SZ").replace(tzinfo=UTC_TZ)
    except ValueError:
        return None


def strip_publish_marker(body: str) -> str:
    if not body:
        return ""
    cleaned = PUBLISH_MARKER_RE.sub("", body)
    cleaned = re.sub(r"\n{3,}", "\n\n", cleaned)
    return cleaned.strip() + "\n"


def run_gh_json(args: list[str], input_bytes: bytes | None = None) -> Any:
    proc = subprocess.run(
        ["gh", *args],
        input=input_bytes,
        capture_output=True,
        check=False,
    )
    if proc.returncode != 0:
        err = proc.stderr.decode("utf-8", errors="replace").strip()
        raise RuntimeError(f"gh komutu başarısız ({' '.join(args)}): {err}")
    out = proc.stdout.decode("utf-8", errors="replace").strip()
    if not out:
        return None
    return json.loads(out)


def fetch_all_releases(repo: str) -> list[dict[str, Any]]:
    data = run_gh_json(["api", "--paginate", "--slurp", f"repos/{repo}/releases?per_page=100"])
    if not isinstance(data, list):
        return []
    releases: list[dict[str, Any]] = []
    for item in data:
        if isinstance(item, list):
            releases.extend(r for r in item if isinstance(r, dict))
        elif isinstance(item, dict):
            releases.append(item)
    return releases


def evaluate_draft_release(release: dict[str, Any], now_utc: dt.datetime) -> tuple[str, str]:
    """
    Taslak sürümün yayınlanıp yayınlanmayacağını değerlendirir.
    Dönüş: (durum, açıklama) -> durum in {"publish", "waiting", "skip"}
    """
    if not release.get("draft"):
        return "skip", "taslak değil"
    body = str(release.get("body") or "")
    scheduled_utc = extract_publish_marker(body)
    if scheduled_utc is None:
        return "skip", "planlı yayın etiketi yok"

    asset_names = {
        str(asset.get("name") or "")
        for asset in (release.get("assets") or [])
        if isinstance(asset, dict)
    }
    missing = REQUIRED_ASSETS - asset_names
    if missing:
        return "skip", f"eksik dosya: {', '.join(sorted(missing))}"

    if scheduled_utc <= now_utc:
        return "publish", format_tr_label(scheduled_utc)
    return "waiting", format_tr_label(scheduled_utc)


def cmd_parse(args: argparse.Namespace) -> int:
    raw = args.value or ""
    try:
        parsed_utc = parse_publish_at(raw)
    except ValueError as exc:
        print(f"❌ {exc}", file=sys.stderr)
        return 1

    now_utc = dt.datetime.now(UTC_TZ).replace(microsecond=0)
    if parsed_utc is None:
        utc_str = ""
        tr_str = ""
        is_future = False
    else:
        utc_str = format_utc_iso(parsed_utc)
        tr_str = format_tr_label(parsed_utc)
        is_future = parsed_utc > (now_utc + dt.timedelta(seconds=30))

    if args.github_output:
        with open(args.github_output, "a", encoding="utf-8") as fh:
            fh.write(f"publish_at_utc={utc_str}\n")
            fh.write(f"publish_at_tr={tr_str}\n")
            fh.write(f"is_future_schedule={'true' if is_future else 'false'}\n")

    if parsed_utc is None:
        print("🚀 Planlı yayın saati girilmedi: derleme bitince hemen yayınlanacak.")
    elif is_future:
        print(f"🗓️ Planlı yayın: {tr_str} (UTC: {utc_str}) — taslak olarak hazırlanacak.")
    else:
        print(
            f"⚠️ Girilen tarih/saat ({tr_str}) geçmişte veya çok yakın; "
            "derleme bitince hemen yayınlanacak."
        )
    return 0


def cmd_publish(args: argparse.Namespace) -> int:
    repo = args.repo.strip()
    if not repo:
        print("❌ Depo adı (--repo) boş olamaz.", file=sys.stderr)
        return 1

    now_utc = dt.datetime.now(UTC_TZ).replace(microsecond=0)
    releases = fetch_all_releases(repo)

    published: list[str] = []
    waiting: list[str] = []

    for rel in releases:
        tag = str(rel.get("tag_name") or rel.get("name") or rel.get("id") or "?")
        status, info = evaluate_draft_release(rel, now_utc)
        if status == "waiting":
            waiting.append(f"`{tag}` → {info}")
            print(f"⏳ Bekliyor: {tag} ({info})")
            continue
        if status != "publish":
            continue

        rel_id = rel.get("id")
        clean_body = strip_publish_marker(str(rel.get("body") or ""))
        payload = json.dumps(
            {
                "draft": False,
                "make_latest": "true",
                "body": clean_body,
            },
            ensure_ascii=False,
        ).encode("utf-8")
        if args.dry_run:
            print(f"🧪 [DRY-RUN] Yayınlanacaktı: {tag} (plan: {info})")
        else:
            run_gh_json(["api", "-X", "PATCH", f"repos/{repo}/releases/{rel_id}", "--input", "-"], payload)
            print(f"🚀 Yayınlandı: {tag} (plan: {info})")
        published.append(f"`{tag}` ({info})")

    summary_path = os.environ.get("GITHUB_STEP_SUMMARY", "").strip()
    if summary_path:
        lines = ["## 🗓️ Planlı Sürüm Kontrolü", ""]
        if published:
            lines.append("**Yayınlanan Sürümler:**")
            lines.extend(f"- 🚀 {item}" for item in published)
            lines.append("")
        if waiting:
            lines.append("**Yayın Saatini Bekleyen Taslaklar:**")
            lines.extend(f"- ⏳ {item}" for item in waiting)
            lines.append("")
        if not published and not waiting:
            lines.append("- Yayın saati bekleyen planlı taslak sürüm bulunamadı.")
        with open(summary_path, "a", encoding="utf-8") as fh:
            fh.write("\n".join(lines) + "\n")

    return 0


def main() -> int:
    parser = argparse.ArgumentParser(description="BİRİZ planlı GitHub sürüm yöneticisi")
    sub = parser.add_subparsers(dest="command", required=True)

    p_parse = sub.add_parser("parse", help="publish_at tarih/saat girişini doğrular")
    p_parse.add_argument("--value", default="")
    p_parse.add_argument("--github-output", default="")
    p_parse.set_defaults(func=cmd_parse)

    p_pub = sub.add_parser("publish", help="Zamanı gelmiş taslak sürümleri yayınlar")
    p_pub.add_argument("--repo", required=True)
    p_pub.add_argument("--dry-run", action="store_true")
    p_pub.set_defaults(func=cmd_publish)

    args = parser.parse_args()
    return args.func(args)


if __name__ == "__main__":
    raise SystemExit(main())
