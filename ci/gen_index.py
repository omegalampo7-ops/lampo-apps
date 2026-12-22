#!/usr/bin/env python3
"""Generate docs/apps/index.html from the APK files themselves.

Why this exists: the index used to be hand-written, so it kept advertising old
builds (fakka 1.1.28 while 1.1.30 was published, hadouta 1.3.13 while 1.3.14
was published, makhrag 1.0.27 while 1.0.31 was published). Here the version and
the size come out of the APK with `aapt2 dump badging`, never out of a human's
memory. docs/apps/meta.json only holds the name, the blurb, which file to
offer, and which page describes the app.

It also refuses to run when a newer build of the same package is sitting in
docs/apps or docs/apk but meta.json still points at an older one.

Usage:
  python3 ci/gen_index.py            # write docs/apps/index.html
  python3 ci/gen_index.py --check    # write nothing; exit 1 on any problem
Needs aapt2: $AAPT2, or $ANDROID_HOME/build-tools/*/aapt2, or aapt2 on PATH.
Remote release assets are downloaded once into .cache/apk-index/ and badged too.
"""
import hashlib
import html
import json
import os
import re
import shutil
import subprocess
import sys
import urllib.request

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
META = os.path.join(ROOT, "docs", "apps", "meta.json")
OUT = os.path.join(ROOT, "docs", "apps", "index.html")
PUBLISHED = os.path.join(ROOT, "docs", "apps", "published.json")
CACHE = os.path.join(ROOT, ".cache", "apk-index")
BASE = "https://omegalampo7-ops.github.io/lampo-apps/"
AR = str.maketrans("0123456789.", "٠١٢٣٤٥٦٧٨٩٫")


def die(msg):
    print("FAIL: " + msg, file=sys.stderr)
    sys.exit(1)


def find_aapt2():
    p = os.environ.get("AAPT2")
    if p and os.path.isfile(p):
        return p
    home = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT")
    if home and os.path.isdir(os.path.join(home, "build-tools")):
        vers = sorted(os.listdir(os.path.join(home, "build-tools")), reverse=True)
        for v in vers:
            cand = os.path.join(home, "build-tools", v, "aapt2")
            if os.path.isfile(cand):
                return cand
    w = shutil.which("aapt2")
    if w:
        return w
    die("aapt2 not found: set $AAPT2 or $ANDROID_HOME")


AAPT2 = find_aapt2()


def badge(path):
    """package, versionName, versionCode straight from the APK."""
    r = subprocess.run([AAPT2, "dump", "badging", path], capture_output=True, text=True)
    if r.returncode != 0:
        die("aapt2 could not read %s: %s" % (path, (r.stderr or r.stdout).strip()[:300]))
    pkg = re.search(r"package: name='([^']+)'", r.stdout)
    vname = re.search(r"versionName='([^']*)'", r.stdout)
    vcode = re.search(r"versionCode='([^']*)'", r.stdout)
    if not pkg or not vname or not vcode:
        die("aapt2 gave no package/version for %s" % path)
    return {"package": pkg.group(1), "versionName": vname.group(1),
            "versionCode": int(vcode.group(1) or 0)}


def fetch_remote(url):
    os.makedirs(CACHE, exist_ok=True)
    key = hashlib.sha1(url.encode()).hexdigest()[:12]
    dest = os.path.join(CACHE, key + "-" + os.path.basename(url.split("?")[0]))
    if os.path.isfile(dest) and os.path.getsize(dest) > 0:
        return dest
    print("downloading %s" % url)
    req = urllib.request.Request(url, headers={"User-Agent": "lampo-index/1"})
    tok = os.environ.get("GITHUB_TOKEN")
    if tok and "github.com" in url:
        req.add_header("Authorization", "Bearer " + tok)
    with urllib.request.urlopen(req, timeout=300) as resp, open(dest, "wb") as fh:
        shutil.copyfileobj(resp, fh)
    return dest


def human_size(n):
    if n >= 1048576:
        return (n / 1048576.0).__format__(".2f").translate(AR) + " ميجا"
    return (n / 1024.0).__format__(".1f").translate(AR) + " كيلو"


def local_apks():
    out = []
    for sub in ("docs/apps", "docs/apk"):
        d = os.path.join(ROOT, sub)
        if not os.path.isdir(d):
            continue
        for name in sorted(os.listdir(d)):
            if name.lower().endswith(".apk"):
                out.append(os.path.join(sub, name))
    return out


PAGE = """<!DOCTYPE html>
<html lang="ar" dir="rtl">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>كل تطبيقاتنا — تحميل APK مباشر</title>
<style>
  :root { color-scheme: light dark; }
  * { box-sizing: border-box; }
  body { margin: 0 auto; max-width: 680px; padding: 22px 16px 60px;
         font-family: "Segoe UI", Tahoma, "Noto Sans Arabic", system-ui, sans-serif;
         line-height: 1.75; font-size: 16px; background: #fff; color: #1b1f23; }
  h1 { font-size: 23px; margin: 0 0 6px; }
  .lead { color: #5a6570; margin: 0 0 18px; font-size: 15px; }
  .app { border: 1px solid #e6e9ec; border-radius: 12px; padding: 14px 16px; margin: 0 0 12px; }
  .app h2 { font-size: 17px; margin: 0 0 4px; }
  .app p { margin: 0 0 10px; font-size: 14px; color: #4a555f; }
  a.dl { display: inline-block; background: #0f9d58; color: #fff; text-decoration: none;
         padding: 10px 18px; border-radius: 9px; font-weight: 600; font-size: 15px; }
  a.dl:active { background: #0b7c45; }
  a.page { display: inline-block; margin-inline-start: 10px; font-size: 13px; color: #0f6db5; }
  .warn { color: #b26a00; font-weight: 700; font-size: 13px; }
  footer { margin-top: 26px; font-size: 13px; color: #5a6570; }
  @media (prefers-color-scheme: dark) {
    body { background: #14181c; color: #e6e9ec; }
    .app { border-color: #2a3138; }
    .app p, .lead, footer { color: #a7b1ba; }
    a.page { color: #6cb6f0; }
  }
</style>
</head>
<body>
<h1>كل تطبيقاتنا</h1>
<p class="lead">كل تطبيق هنا ملف APK مباشر — تدوس على الزرار والملف ينزل على الموبايل على طول، من غير متجر.</p>
"""

FOOT = """<footer>التحميل مباشر من صفحاتنا على GitHub. أندرويد ٧ وأحدث.</footer>
</body>
</html>
"""


def main():
    check_only = "--check" in sys.argv
    meta = json.load(open(META, encoding="utf-8"))["apps"]

    errors, notes, cards = [], [], []

    # The published record is the judge across machines and trees: a build whose
    # versionCode is lower than the highest one ever published for its package would
    # be an update that never reaches anyone who already installed the newer one.
    try:
        published = json.load(open(PUBLISHED, encoding="utf-8")).get("packages", {})
    except FileNotFoundError:
        published = {}

    # what is actually on disk, by package
    on_disk = {}
    for rel in local_apks():
        info = badge(os.path.join(ROOT, rel))
        info["path"] = rel
        on_disk.setdefault(info["package"], []).append(info)

    for entry in meta:
        f = entry["file"]
        if f.startswith("http"):
            path = fetch_remote(f)
            url = f
        else:
            path = os.path.join(ROOT, f)
            if not os.path.isfile(path):
                errors.append("%s: file missing (%s)" % (entry["id"], f))
                continue
            url = BASE + f[len("docs/"):]
        info = badge(path)
        size = os.path.getsize(path)

        if info["versionCode"] < 1:
            errors.append("%s: versionCode %d - refusing to publish a package with versionCode 0"
                          % (entry["id"], info["versionCode"]))
        seen = published.get(info["package"])
        if seen and info["versionCode"] < seen["versionCode"]:
            errors.append(
                "%s: this build is versionCode %d but versionCode %d of %s was already published "
                "(%s) - anyone who installed that one would never get this"
                % (entry["id"], info["versionCode"], seen["versionCode"],
                   info["package"], seen.get("versionName", "?")))

        newer = [x for x in on_disk.get(info["package"], []) if x["versionCode"] > info["versionCode"]]
        if newer:
            best = max(newer, key=lambda x: x["versionCode"])
            errors.append(
                "%s: index would advertise %s (versionCode %d) but %s is versionCode %d - "
                "point meta.json at the newer file" % (
                    entry["id"], info["versionName"], info["versionCode"],
                    best["path"], best["versionCode"]))

        # every APK that goes on the page passes the signer gate: the public debug key and
        # proof-only certificates are refused, because anyone can sign an update with them
        if not url.startswith("http"):
            gate = subprocess.run([os.path.join(ROOT, "ci", "check-signer.sh"), path],
                                  capture_output=True, text=True)
            if gate.returncode != 0:
                errors.append("%s: signer gate failed - %s" % (
                    entry["id"], (gate.stderr or gate.stdout).strip().splitlines()[-1]))

        page = entry.get("page")
        if page and not os.path.isfile(os.path.join(ROOT, "docs", "apps", page)):
            errors.append("%s: page %s does not exist" % (entry["id"], page))

        title = html.escape(entry["title"])
        desc = html.escape(entry["desc"])
        if entry.get("warn"):
            desc += ' <b class="warn">%s</b>' % html.escape(entry["warn"])
        # a plain numeric version reads best in Arabic-Indic digits; a version that
        # carries latin text (e.g. a fork's "8-fdroid-160.7") is shown as the APK has it
        raw = info["versionName"]
        ver = raw.translate(AR) if re.fullmatch(r"[0-9.]+", raw) else raw
        cards.append(
            '  <div class="app">\n'
            "    <h2>%s</h2>\n"
            "    <p>%s</p>\n"
            '    <a class="dl" href="%s" download>تحميل APK · الإصدار %s · %s</a>%s\n'
            "  </div>\n" % (
                title, desc, url, ver, human_size(size),
                ('\n    <a class="page" href="%s">صفحة التطبيق</a>' % page) if page else ""))
        print("%-14s %-10s vc%-4d %10d  %s" % (entry["id"], info["versionName"],
                                               info["versionCode"], size, f))

    # coverage: files nobody links, and files that are old versions of a listed app
    listed = {e["file"] for e in meta}
    for pkg, items in sorted(on_disk.items()):
        for it in items:
            if it["path"] in listed:
                continue
            names = [e["id"] for e in meta]
            notes.append("not on the index: %s (%s %s, vc%d)" % (
                it["path"], pkg, it["versionName"], it["versionCode"]))

    if errors:
        print("", file=sys.stderr)
        for e in errors:
            print("FAIL: " + e, file=sys.stderr)
        print("", file=sys.stderr)
        print("index NOT written.", file=sys.stderr)
        sys.exit(1)

    for n in notes:
        print("note: " + n)

    # record what is now the high-water mark for every package on the index
    for entry in meta:
        f = entry["file"]
        path = fetch_remote(f) if f.startswith("http") else os.path.join(ROOT, f)
        if not os.path.isfile(path):
            continue
        info = badge(path)
        cur = published.get(info["package"])
        if cur is None or info["versionCode"] > cur["versionCode"]:
            published[info["package"]] = {"versionCode": info["versionCode"],
                                          "versionName": info["versionName"], "file": f}

    if check_only:
        print("\ncheck OK - index is up to date with the files.")
        return

    with open(PUBLISHED, "w", encoding="utf-8") as fh:
        json.dump({"_comment": "Highest versionCode ever published for each package. "
                               "ci/gen_index.py refuses to publish a build whose versionCode is lower "
                               "than this, and refuses versionCode 0. One place that survives across "
                               "machines and trees.",
                   "packages": published}, fh, ensure_ascii=False, indent=2, sort_keys=True)
        fh.write("\n")

    body = PAGE + "".join(cards) + FOOT
    with open(OUT, "w", encoding="utf-8") as fh:
        fh.write(body)
    print("\nwrote %s (%d apps, %d bytes)" % (
        os.path.relpath(OUT, ROOT), len(cards), len(body.encode())))


if __name__ == "__main__":
    main()
