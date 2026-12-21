#!/usr/bin/env python3
"""Keep docs/apps/<app>.html in step with the APKs in apps/.

Reads each published APK (versionName, versionCode, minSdk, size, SHA-256) and
rewrites only those fields in the matching page. Everything else in the page is
left exactly as it is.

Usage:
    python3 ci/pages-sync.py            # rewrite the pages in place
    python3 ci/pages-sync.py --check    # exit 1 if any page is out of date

Run it after a new APK lands, so a page can never promise a version, a size or a
hash that the file it links to does not have.
"""
import hashlib
import os
import re
import struct
import sys
import zipfile

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
APPS_DIR = os.path.join(ROOT, "apps")
PAGES_DIR = os.path.join(ROOT, "docs", "apps")

AR_DIGITS = str.maketrans("0123456789", "٠١٢٣٤٥٦٧٨٩")
MONTHS = {
    1: "يناير", 2: "فبراير", 3: "مارس", 4: "أبريل", 5: "مايو", 6: "يونيو",
    7: "يوليو", 8: "أغسطس", 9: "سبتمبر", 10: "أكتوبر", 11: "نوفمبر", 12: "ديسمبر",
}


def ar(text):
    return str(text).translate(AR_DIGITS)


def read_manifest_strings(data):
    """Return (strings, elements) from a binary AndroidManifest.xml."""
    off, strings, elements = 8, [], []
    while off < len(data):
        if off + 8 > len(data):
            break
        typ, header_size, size = struct.unpack_from("<HHI", data, off)
        if size <= 0:
            break
        if typ == 0x0001:  # string pool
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
        elif typ == 0x0102:  # start element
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
    return strings, elements


def apk_facts(path):
    with zipfile.ZipFile(path) as z:
        manifest = z.read("AndroidManifest.xml")
    _strings, elements = read_manifest_strings(manifest)
    facts = {}
    for tag, attrs in elements:
        if tag == "manifest":
            facts["package"] = attrs.get("package")
            facts["versionName"] = attrs.get("versionName")
            facts["versionCode"] = attrs.get("versionCode")
        elif tag == "uses-sdk":
            facts["minSdk"] = attrs.get("minSdkVersion")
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


def mb(size_bytes):
    """Size in MB, Arabic-Indic digits and Arabic decimal separator, up to 2 dp."""
    text = "%.2f" % (size_bytes / 1_000_000)
    if text.endswith("0"):
        text = text[:-1]
    if text.endswith("."):
        text = text[:-1]
    return text.replace(".", "\u066b").translate(AR_DIGITS)


def sync_page(page_path, facts, today):
    src = open(page_path, encoding="utf-8").read()
    out = src
    fname = facts["file"]
    version = str(facts["versionName"])
    code = str(facts["versionCode"])
    size_bytes = "{:,}".format(facts["size"])
    size_mb = mb(facts["size"])
    sha = facts["sha256"]

    # the file the page links to and names
    out = re.sub(r"apps/%s-[0-9][0-9.]*\.apk" % re.escape(facts["slug"]),
                 "apps/" + fname, out)
    out = re.sub(r"<code>%s-[0-9][0-9.]*\.apk</code>" % re.escape(facts["slug"]),
                 "<code>" + fname + "</code>", out)

    # the details table
    out = re.sub(r"<td>الإصدار</td><td>[^<]*</td>",
                 "<td>الإصدار</td><td>%s (versionCode %s)</td>" % (version, code), out)
    out = re.sub(r"<td>الحجم</td><td>[^<]*</td>",
                 "<td>الحجم</td><td>%s بايت · %s ميجا</td>" % (size_bytes, size_mb), out)
    out = re.sub(r'<td>SHA-256</td><td><code class="sha">[0-9a-fA-F]*</code></td>',
                 '<td>SHA-256</td><td><code class="sha">%s</code></td>' % sha, out)

    # the hero line and the download button
    out = re.sub(r"(<div class=\"meta\">الإصدار )[٠-٩][٠-٩.٫]*",
                 lambda m: m.group(1) + ar(version), out, count=1)
    out = re.sub(r"(<div class=\"meta\">[^<]*?· )[٠-٩][٠-٩.٫]*( ميجا)",
                 lambda m: m.group(1) + size_mb + m.group(2), out, count=1)
    out = re.sub(r"(تحميل [^<(]*?)[٠-٩][٠-٩.٫]*( \(APK · )[٠-٩][٠-٩.٫]*( ميجا\))",
                 lambda m: m.group(1) + ar(version) + m.group(2) + size_mb + m.group(3), out)

    # structured data
    out = re.sub(r'"softwareVersion":"[^"]*"', '"softwareVersion":"%s"' % version, out)
    out = re.sub(r'"fileSize":"[^"]*"', '"fileSize":"%sMB"' % size_mb, out)

    # last-updated date in the hero line and in the table
    out = re.sub(r"(<div class=\"meta\">[^<]*· آخر تحديث )[^<]*(</div>)",
                 lambda m: m.group(1) + today + m.group(2), out)
    out = re.sub(r"<td>آخر تحديث</td><td>[^<]*</td>",
                 "<td>آخر تحديث</td><td>%s</td>" % today, out)

    return src, out


def broken_links(page_path):
    """APK files a page links to that are not in apps/ (a link that would 404)."""
    src = open(page_path, encoding="utf-8").read()
    missing = []
    for name in set(re.findall(r"apps/([A-Za-z0-9._-]+\.apk)", src)):
        if not os.path.exists(os.path.join(APPS_DIR, name)):
            missing.append(name)
    return sorted(missing)


def main():
    check_only = "--check" in sys.argv
    today = os.environ.get("PAGES_TODAY", "").strip()
    if not today:
        import datetime
        now = datetime.date.today()
        today = "%s %s %s" % (ar(now.day), MONTHS[now.month], ar(now.year))

    latest = pick_latest()
    if not latest:
        print("no APKs in apps/")
        return 0

    broken = {}
    for page_name in sorted(os.listdir(PAGES_DIR)):
        if not page_name.endswith(".html"):
            continue
        missing = broken_links(os.path.join(PAGES_DIR, page_name))
        if missing:
            broken[page_name] = missing

    stale = []
    for slug, facts in sorted(latest.items()):
        page = os.path.join(PAGES_DIR, slug + ".html")
        if not os.path.exists(page):
            print("%-14s no page (skipped)" % slug)
            continue
        src, out = sync_page(page, facts, today)
        if src != out:
            stale.append(slug)
            if not check_only:
                open(page, "w", encoding="utf-8").write(out)
        print("%-14s %s %s code=%s %s bytes sha=%s %s" % (
            slug, facts["file"], facts["versionName"], facts["versionCode"],
            facts["size"], facts["sha256"][:12],
            "UPDATED" if src != out else "in sync"))

    if broken:
        for page_name, missing in sorted(broken.items()):
            print("BROKEN %s links to a missing file: %s" % (page_name, ", ".join(missing)))
        return 1

    if check_only and stale:
        print("out of date: %s" % ", ".join(stale))
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
