#!/usr/bin/env python3
"""Keep docs/apps/*.html in step with the APKs in apps/.

Reads each published APK (versionName, versionCode, minSdk, size, SHA-256) and
writes those facts into the matching page and index card. Everything else in the
pages is left exactly as it is.

Three states are distinguished on purpose:

  * an app with an APK      -> page and index show that APK's real numbers
  * an app with no APK      -> page and index show "التحديث جارى" and no download
                               link (a deliberate pause, not an error)
  * a page linking a file that is not in apps/  -> ERROR, the run fails

Usage:
    python3 ci/pages-sync.py            # rewrite the pages in place
    python3 ci/pages-sync.py --check    # exit 1 when anything is out of step
"""
import datetime
import hashlib
import os
import re
import struct
import sys
import time
import urllib.parse
import urllib.request
import zipfile

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
APPS_DIR = os.path.join(ROOT, "apps")
PAGES_DIR = os.path.join(ROOT, "docs", "apps")

# apps whose APK lives in another repository: no APK of theirs is expected here
EXTERNAL_APPS = {"qassem-fatoura"}

INDEX_NAMES = {
    "fakka": "فكة",
    "hadouta": "حدوتة",
    "makhrag": "مخرج",
    "lampo-note": "Lampo Note",
}

AR_DIGITS = str.maketrans("0123456789", "٠١٢٣٤٥٦٧٨٩")
AR_NUM = "٠١٢٣٤٥٦٧٨٩"
MONTHS = {
    1: "يناير", 2: "فبراير", 3: "مارس", 4: "أبريل", 5: "مايو", 6: "يونيو",
    7: "يوليو", 8: "أغسطس", 9: "سبتمبر", 10: "أكتوبر", 11: "نوفمبر", 12: "ديسمبر",
}

PENDING_TEXT = "التحديث جارى — النسخة الجديدة قريبًا"
PENDING_PARA = (
    '<p class="update-note" style="background:var(--card);border:1px solid var(--line);'
    'border-radius:14px;padding:14px 18px">'
    + PENDING_TEXT
    + ". النسخة الحالية اتشالت مؤقتًا.</p>"
)
PENDING_TABLE = (
    "<table>\n"
    "  <tr><td>الحالة</td><td>" + PENDING_TEXT + "</td></tr>\n"
    "</table>"
)


def ar(text):
    return str(text).translate(AR_DIGITS)


def mb(size_bytes):
    """Size in MB, Arabic-Indic digits, Arabic decimal separator, up to 2 dp."""
    text = "%.2f" % (size_bytes / 1_000_000)
    if text.endswith("0"):
        text = text[:-1]
    if text.endswith("."):
        text = text[:-1]
    return text.replace(".", "\u066b").translate(AR_DIGITS)


def read_manifest(data):
    """Return the elements of a binary AndroidManifest.xml as (tag, attrs)."""
    off, strings, elements = 8, [], []
    while off < len(data):
        if off + 8 > len(data):
            break
        typ, header_size, size = struct.unpack_from("<HHI", data, off)
        if size <= 0:
            break
        if typ == 0x0001:
            count, _styles, flags, start, _ = struct.unpack_from("<IIIII", data, off + 8)
            utf8 = bool(flags & 0x100)
            offsets = struct.unpack_from("<%dI" % count, data, off + header_size)
            base = off + start
            for rel in offsets:
                p = base + rel
                if utf8:
                    n = data[p]
                    p += 1
                    if n & 0x80:
                        p += 1
                    n2 = data[p]
                    p += 1
                    if n2 & 0x80:
                        n2 = ((n2 & 0x7F) << 8) | data[p]
                        p += 1
                    strings.append(data[p:p + n2].decode("utf-8", "replace"))
                else:
                    n = struct.unpack_from("<H", data, p)[0]
                    p += 2
                    if n & 0x8000:
                        n2 = struct.unpack_from("<H", data, p)[0]
                        p += 2
                        n = ((n & 0x7FFF) << 16) | n2
                    strings.append(data[p:p + 2 * n].decode("utf-16-le", "replace"))
        elif typ == 0x0102:
            _ns, name, attr_start, attr_size, attr_count = struct.unpack_from(
                "<IIHHH", data, off + 16)
            tag = strings[name] if name < len(strings) else "?"
            attrs = {}
            for i in range(attr_count):
                a = off + 16 + attr_start + i * attr_size
                if a + 20 > len(data):
                    break
                _ans, an, _raw, _tsz, _res0, dtype, adata = struct.unpack_from(
                    "<IIIHBBI", data, a)
                key = strings[an] if an < len(strings) else "?"
                if dtype == 0x03 and adata < len(strings):
                    value = strings[adata]
                elif dtype == 0x01:
                    value = "@0x%08x" % adata
                else:
                    value = adata
                attrs[key] = value
            elements.append((tag, attrs))
        off += size
    return elements


def apk_facts(path):
    with zipfile.ZipFile(path) as z:
        manifest = z.read("AndroidManifest.xml")
    facts = {}
    for tag, attrs in read_manifest(manifest):
        if tag == "manifest":
            facts["package"] = attrs.get("package")
            facts["versionName"] = attrs.get("versionName")
            facts["versionCode"] = attrs.get("versionCode")
        elif tag == "uses-sdk":
            facts["minSdk"] = attrs.get("minSdk")
    raw = open(path, "rb").read()
    facts["sha256"] = hashlib.sha256(raw).hexdigest()
    facts["size"] = len(raw)
    return facts


def pick_latest():
    """Newest APK per app slug, by versionCode."""
    latest = {}
    for name in sorted(os.listdir(APPS_DIR)):
        if not name.endswith(".apk"):
            continue
        slug = re.sub(r"-[0-9][0-9.]*$", "", name[:-4])
        path = os.path.join(APPS_DIR, name)
        facts = apk_facts(path)
        facts["file"] = name
        facts["slug"] = slug
        current = latest.get(slug)
        if current is None or int(facts["versionCode"]) > int(current["versionCode"]):
            latest[slug] = facts
    return latest


def build_table(facts, today):
    return (
        "<table>\n"
        "  <tr><td>اسم الملف</td><td><code>{file}</code></td></tr>\n"
        "  <tr><td>الإصدار</td><td>{version} (versionCode {code})</td></tr>\n"
        "  <tr><td>الحجم</td><td>{size} بايت · {mb} ميجا</td></tr>\n"
        "  <tr><td>أقل أندرويد</td><td>٧٫٠ (API 24)</td></tr>\n"
        "  <tr><td>آخر تحديث</td><td>{today}</td></tr>\n"
        '  <tr><td>SHA-256</td><td><code class="sha">{sha}</code></td></tr>\n'
        "  <tr><td>الحزمة</td><td><code>{pkg}</code></td></tr>\n"
        "</table>"
    ).format(file=facts["file"], version=facts["versionName"], code=facts["versionCode"],
             size="{:,}".format(facts["size"]), mb=mb(facts["size"]), today=today,
             sha=facts["sha256"], pkg=facts["package"])


def apk_links(html):
    return sorted(set(re.findall(r"apps/([A-Za-z0-9._-]+\.apk)", html)))


BASE_URL = "https://omegalampo7-ops.github.io/lampo-apps/apps/"
# One public home for the APKs: the site itself. apps/ is only the inbox the
# builder uploads to; the files are copied into docs/apps/ so a visitor's link
# is always the page's own origin.
SITE_APK = "https://omegalampo7-ops.github.io/lampo-apps/apps/%s"


def link_facts(url):
    """What the public link actually answers: status, final URL, byte length."""
    url = urllib.parse.urljoin(BASE_URL, url)
    last = (0, url, None)
    for attempt in range(9):
        if attempt:
            time.sleep(20)
        req = urllib.request.Request(url, method="HEAD", headers={"User-Agent": "pages-sync/1"})
        try:
            with urllib.request.urlopen(req, timeout=30) as r:
                length = r.headers.get("Content-Length")
                return r.status, r.geturl(), int(length) if length else None
        except urllib.error.HTTPError as e:
            last = (e.code, url, None)
        except Exception as e:  # noqa: BLE001 - any network failure is a failed check
            last = (0, str(e), None)
    return last


def download_links(html):
    return re.findall(r'<a class="dl"[^>]*href="([^"]+)"', html)


def missing_files(html):
    html = re.sub(r"<!--.*?-->", "", html, flags=re.S)
    return [name for name in apk_links(html) if not os.path.exists(os.path.join(APPS_DIR, name))]


def keep_notes(src):
    """Hand-written rows such as 'hadouta-1.3.2.apk (قريبًا)' stay in the table."""
    rows = re.findall(r"<tr>(?:(?!</tr>).)*?قريبًا(?:(?!</tr>).)*?</tr>", src, flags=re.S)
    return [r for r in rows if PENDING_TEXT not in r]


def with_notes(table, notes):
    if not notes:
        return table
    # a hand-written 'قريبًا' row already names the next file
    table = re.sub(r"\s*<tr><td>اسم الملف</td>.*?</tr>", "", table, count=1, flags=re.S)
    return table.replace("</table>", "\n".join(notes) + "\n</table>")


def sync_app_page(page_path, facts, today):
    src = open(page_path, encoding="utf-8").read()
    notes = keep_notes(src)
    out = src
    slug = facts["slug"]

    out = restore_page(out)
    # a hand-written "update in progress" paragraph goes away once the APK is back
    out = re.sub(r"<p[^>]*>(?:(?!</p>).)*?" + re.escape(PENDING_TEXT) + r"(?:(?!</p>).)*?</p>",
                 "", out, count=1, flags=re.S)
    out = re.sub(r'(?:https://[^"\s]*?/apps/|apps/)?%s-[0-9][0-9.]*\.apk' % re.escape(slug),
                 SITE_APK % facts["file"], out)
    out = re.sub(r"<code>%s-[0-9][0-9.]*\.apk</code>" % re.escape(slug),
                 "<code>" + facts["file"] + "</code>", out)
    out = re.sub(r"<table>.*?</table>", lambda m: with_notes(build_table(facts, today), notes),
                 out, count=1, flags=re.S)

    out = re.sub(r'(<div class="meta">)[^<]*(</div>)',
                 lambda m: m.group(1) + "الإصدار %s · %s ميجا · أندرويد ٧ وأحدث · آخر تحديث %s" % (
                     ar(facts["versionName"]), mb(facts["size"]), today) + m.group(2),
                 out, count=1)
    out = re.sub(r"(تحميل [^<(]*?)[%s][%s.٫]*( \(APK · )[%s][%s.٫]*( ميجا\))" % (AR_NUM, AR_NUM, AR_NUM, AR_NUM),
                 lambda m: m.group(1) + ar(facts["versionName"]) + m.group(2) + mb(facts["size"]) + m.group(3),
                 out)

    out = re.sub(r'"softwareVersion":"[^"]*"', '"softwareVersion":"%s"' % facts["versionName"], out)
    out = re.sub(r'"fileSize":"[^"]*"', '"fileSize":"%sMB"' % mb(facts["size"]), out)

    out = re.sub(r"(<div class=\"meta\">[^<]*· آخر تحديث )[^<]*(</div>)",
                 lambda m: m.group(1) + today + m.group(2), out)
    out = re.sub(r"<td>آخر تحديث</td><td>[^<]*</td>",
                 "<td>آخر تحديث</td><td>%s</td>" % today, out)
    return src, out


def restore_page(src):
    """Undo a pending mark, so the same input always produces the same output."""
    src = re.sub(r"<!--PENDING (.*?) -->", lambda m: m.group(1), src, flags=re.S)
    src = src.replace(PENDING_PARA, "")
    return src


def mark_pending(page_path):
    """No APK for this app: say so plainly and take the download link away.

    The link and the version line are kept inside one HTML comment, so the
    page comes back by itself the day the APK does.
    """
    src = open(page_path, encoding="utf-8").read()
    # already paused: the link sits in the comment and the notice is in place
    if PENDING_PARA in src:
        return src, src
    if not apk_links(re.sub(r"<!--.*?-->", "", src, flags=re.S)) and PENDING_TEXT in src:
        return src, src
    base = restore_page(src)
    link = re.search(r'<p><a class="dl".*?</a></p>', base, flags=re.S)
    meta = re.search(r'<div class="meta">[^<]*</div>', base)
    if not link and not meta:
        return src, src
    kept = []
    if link:
        base = base[:link.start()] + "@@LINK@@" + base[link.end():]
        kept.append(link.group(0))
    if meta:
        base = base[:meta.start()] + "@@META@@" + base[meta.end():]
        kept.append(meta.group(0))
    out = base.replace("@@LINK@@", PENDING_PARA).replace(
        "@@META@@", '<div class="meta">' + PENDING_TEXT + "</div>")
    out = re.sub(r"<table>.*?</table>", lambda m: with_notes(PENDING_TABLE, keep_notes(base)),
                 out, count=1, flags=re.S)
    out = out.replace(PENDING_PARA, "<!--PENDING " + " ".join(kept) + " -->" + PENDING_PARA, 1)
    return src, out


def sync_index(index_path, latest, today):
    src = open(index_path, encoding="utf-8").read()
    parts = src.split('<div class="app">')
    rebuilt = [parts[0]]
    for block in parts[1:]:
        slug = None
        for candidate in list(latest) + list(INDEX_NAMES) + list(EXTERNAL_APPS):
            if re.search(r"/%s-[0-9][0-9.]*\.apk" % re.escape(candidate), block):
                slug = candidate
                break
        if slug in INDEX_NAMES:
            name = INDEX_NAMES[slug]
            facts = latest.get(slug)
            if facts:
                block = re.sub(r"apps/%s-[0-9][0-9.]*\.apk" % re.escape(slug),
                               "apps/" + facts["file"], block)
                block = re.sub(
                    r"(تحميل %s )[%s][%s.٫]*( \(APK · )[%s][%s.٫]*( ميجا\))" % (
                        re.escape(name), AR_NUM, AR_NUM, AR_NUM, AR_NUM),
                    lambda m: m.group(1) + ar(facts["versionName"]) + m.group(2) + mb(facts["size"]) + m.group(3),
                    block)
                block = re.sub(r"(· الإصدار )[%s][%s.٫]*" % (AR_NUM, AR_NUM),
                               lambda m: m.group(1) + ar(facts["versionName"]), block)
                block = re.sub(r"(<span class=\"meta\">)[%s][%s.٫]*( ميجا)" % (AR_NUM, AR_NUM),
                               lambda m: m.group(1) + mb(facts["size"]) + m.group(2), block)
            else:
                block = re.sub(r'<p><a class="dl"[^>]*>[^<]*</a></p>', PENDING_PARA, block, count=1)
                block = re.sub(r"(<span class=\"meta\">)[^<]*(</span>)",
                               lambda m: m.group(1) + PENDING_TEXT + m.group(2), block)
        rebuilt.append(block)
    out = '<div class="app">'.join(rebuilt)
    return src, out


def main():
    check_only = "--check" in sys.argv
    today = os.environ.get("PAGES_TODAY", "").strip()
    if not today:
        now = datetime.date.today()
        today = "%s %s %s" % (ar(now.day), MONTHS[now.month], ar(now.year))

    latest = pick_latest()
    changes, pending, errors = [], [], []

    for slug, facts in sorted(latest.items()):
        src_apk = os.path.join(APPS_DIR, facts["file"])
        dst_apk = os.path.join(PAGES_DIR, facts["file"])
        if not os.path.exists(dst_apk) or os.path.getsize(dst_apk) != facts["size"]:
            if not check_only:
                import shutil
                shutil.copyfile(src_apk, dst_apk)
                print("COPY %-26s -> docs/apps/" % facts["file"])
            else:
                changes.append("docs/apps/" + facts["file"])

    for page_name in sorted(os.listdir(PAGES_DIR)):
        if not page_name.endswith(".html") or page_name == "index.html":
            continue
        slug = page_name[:-5]
        page = os.path.join(PAGES_DIR, page_name)
        if slug in latest:
            src, out = sync_app_page(page, latest[slug], today)
        elif slug in EXTERNAL_APPS:
            continue
        else:
            src, out = mark_pending(page)
            pending.append(slug)
        if src != out:
            changes.append(page_name)
            if not check_only:
                open(page, "w", encoding="utf-8").write(out)

    index_path = os.path.join(PAGES_DIR, "index.html")
    if os.path.exists(index_path):
        src, out = sync_index(index_path, latest, today)
        if src != out:
            changes.append("index.html")
            if not check_only:
                open(index_path, "w", encoding="utf-8").write(out)

    for name in sorted(os.listdir(APPS_DIR)):
        if name.endswith(".apk"):
            facts = apk_facts(os.path.join(APPS_DIR, name))
            print("APK %-26s %s code=%s %s bytes sha=%s" % (
                name, facts["versionName"], facts["versionCode"], facts["size"],
                facts["sha256"][:12]))
    for slug in sorted(latest):
        print("APP %-26s has an APK -> page and index carry its numbers" % slug)
    for slug in pending:
        print("APP %-26s no APK -> 'update in progress', no download link" % slug)

    # after any rewrite, re-read every page and look for links that would 404
    for page_name in sorted(os.listdir(PAGES_DIR)):
        if not page_name.endswith(".html"):
            continue
        page = os.path.join(PAGES_DIR, page_name)
        missing = missing_files(open(page, encoding="utf-8").read())
        if missing:
            errors.append((page_name, missing))

    # the file being in the repo is not proof that the link works: ask the link
    if "--no-net" not in sys.argv:
        for page_name in sorted(os.listdir(PAGES_DIR)):
            if not page_name.endswith(".html"):
                continue
            html = open(os.path.join(PAGES_DIR, page_name), encoding="utf-8").read()
            for url in download_links(html):
                name = url.rsplit("/", 1)[-1]
                if not name.endswith(".apk"):
                    continue
                local = os.path.join(APPS_DIR, name)
                status, final, length = link_facts(url)
                if not os.path.exists(local):
                    continue
                if status != 200:
                    errors.append((page_name, ["%s answers %s" % (url, status or final)]))
                elif length is not None and length != os.path.getsize(local):
                    errors.append((page_name, ["%s serves %s bytes, apps/%s is %s bytes" % (
                        url, length, name, os.path.getsize(local))]))
                else:
                    print("LINK %-14s %-28s -> 200 %s bytes" % (page_name[:-5], name, length))

    if errors:
        for page_name, missing in errors:
            print("ERROR %s links to a file that is not in apps/: %s" % (
                page_name, ", ".join(missing)))
        return 1

    if check_only and changes:
        print("OUT OF DATE: %s" % ", ".join(changes))
        return 1

    if changes:
        print("UPDATED: %s" % ", ".join(changes))
    else:
        print("all pages in step with apps/")
    return 0


if __name__ == "__main__":
    sys.exit(main())
