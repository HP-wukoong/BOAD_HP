#!/usr/bin/env python3
"""Gom nhat ky loi GBOAD HP tu Firebase (/logs) thanh GitHub Issue (nhan auto-log), roi xoa log da gom.
Chay trong GitHub Actions: GITHUB_TOKEN, GITHUB_REPOSITORY va MOT trong hai khoa:
  - FB_SA_JSON (khuyen dung): khoa tai khoan dich vu; script dang nhap duoi ten "log-bot" (auth_variable_override)
    nen luat Firebase chi cho doc/xoa nhanh /logs - lo khoa cung khong dong duoc vao du lieu khac.
  - FB_SECRET (cu): Database secret, toan quyen."""
import hashlib, json, os, re, sys, urllib.request, urllib.error

REPO = os.environ["GITHUB_REPOSITORY"]
GH = os.environ["GITHUB_TOKEN"]
SECRET = os.environ.get("FB_SECRET", "").strip()
SA = os.environ.get("FB_SA_JSON", "").strip()

def sa_token(sa):
    """doi khoa tai khoan dich vu lay access token (JWT ky RS256)"""
    import base64, time
    from cryptography.hazmat.primitives import hashes, serialization
    from cryptography.hazmat.primitives.asymmetric import padding
    b64 = lambda b: base64.urlsafe_b64encode(b).rstrip(b"=")
    now = int(time.time())
    claim = {"iss": sa["client_email"], "aud": "https://oauth2.googleapis.com/token", "iat": now, "exp": now + 3000,
             "scope": "https://www.googleapis.com/auth/firebase.database https://www.googleapis.com/auth/userinfo.email"}
    seg = b64(json.dumps({"alg": "RS256", "typ": "JWT"}).encode()) + b"." + b64(json.dumps(claim).encode())
    key = serialization.load_pem_private_key(sa["private_key"].encode(), None)
    jwt = seg + b"." + b64(key.sign(seg, padding.PKCS1v15(), hashes.SHA256()))
    body = urllib.parse.urlencode({"grant_type": "urn:ietf:params:oauth:grant-type:jwt-bearer", "assertion": jwt.decode()}).encode()
    with urllib.request.urlopen(urllib.request.Request("https://oauth2.googleapis.com/token", data=body), timeout=30) as f:
        return json.loads(f.read().decode())["access_token"]

import urllib.parse
if SA:
    AUTHQ = "access_token=" + sa_token(json.loads(SA)) + "&auth_variable_override=" + urllib.parse.quote(json.dumps({"uid": "log-bot"}))
    print("dang nhap bang tai khoan dich vu (log-bot)")
elif SECRET:
    AUTHQ = "auth=" + SECRET
else:
    print("Chua co FB_SA_JSON / FB_SECRET -> bo qua"); sys.exit(0)

def req(url, method="GET", data=None, headers=None):
    h = {"User-Agent": "gboad-log-bot"}; h.update(headers or {})
    body = json.dumps(data).encode() if data is not None else None
    if body is not None: h["Content-Type"] = "application/json"
    r = urllib.request.Request(url, data=body, method=method, headers=h)
    with urllib.request.urlopen(r, timeout=30) as f:
        t = f.read().decode()
        return json.loads(t) if t else None

def gh(path, method="GET", data=None):
    return req("https://api.github.com/repos/%s%s" % (REPO, path), method, data,
               {"Authorization": "Bearer " + GH, "Accept": "application/vnd.github+json"})

dbs = json.load(open("update.json")).get("statsDb", [])
if isinstance(dbs, str): dbs = [dbs]
logs, db = None, None
for u in dbs:
    u = u.rstrip("/")
    try:
        logs = req(u + "/logs.json?" + AUTHQ); db = u; break
    except Exception as e:
        print("thu", u, "->", e)
if db is None: print("Khong doc duoc database"); sys.exit(1)
print("database:", db)
try: print("so may da dem:", req(db + "/stats/total.json"))
except Exception as e: print("stats:", e)
if os.environ.get("SELFTEST"):
    import time
    test = {"t": int(time.time()*1000), "kind": "selftest", "msg": "kiem tra luat ghi", "v": "test", "app": "x", "direct": False}
    try:
        r = urllib.request.Request(db + "/logs.json", data=json.dumps(test).encode(), method="POST", headers={"Content-Type": "application/json"})
        with urllib.request.urlopen(r, timeout=20) as f: print("selftest ghi khong can khoa:", f.status, f.read().decode())
    except urllib.error.HTTPError as e: print("selftest bi tu choi:", e.code, e.read().decode())
    logs = req(db + "/logs.json?" + AUTHQ)
    print("so log hien co:", len(logs or {}), [v.get("kind") for v in (logs or {}).values()][:20])
    sys.exit(0)
if not logs: print("Khong co log moi"); sys.exit(0)

def sig(o):
    k = o.get("kind", "?")
    d = o.get("detail") or ""
    # chu ky loi: loai + dong dau stack trong ma cua app (hoac thong diep da bo so)
    m = re.search(r"at (vn\.hp\.bskey\.[\w$.]+)\(", d)
    base = m.group(1) if m else re.sub(r"\d+", "#", (o.get("msg") or "")[:80])
    if k in ("desync", "mismatch"): base = o.get("app", "?")
    return k, base

# ban ghi chan doan go: moi lan ghi -> 1 issue rieng, ghep cac phan theo thu tu
traces = {}
for key, o in logs.items():
    if isinstance(o, dict) and o.get("kind") == "trace":
        traces.setdefault(o.get("trace", "?"), []).append(o)
for tid, parts in traces.items():
    parts.sort(key=lambda o: o.get("part", 0))
    body = "".join(p.get("detail", "") for p in parts)
    head = parts[0]
    gh("/issues", "POST", {"title": "[auto-log] trace · %s · %s" % (head.get("app", "?"), tid), "labels": ["auto-log", "trace"],
        "body": "Bản ghi chẩn đoán gõ · v%s · %s · sdk %s · %d/%s phần\n\n```\n%s\n```" % (head.get("v"), head.get("dev"), head.get("sdk"), len(parts), head.get("parts"), body[:60000])})
    print("trace", tid, len(parts))

groups = {}
for key, o in logs.items():
    if not isinstance(o, dict): continue
    if o.get("kind") in ("selftest", "trace"): continue
    groups.setdefault(sig(o), []).append((key, o))

open_issues = gh("/issues?state=open&labels=auto-log&per_page=100") or []
by_tag = {}
for i in open_issues:
    m = re.search(r"<!-- sig:(\w+) -->", i.get("body") or "")
    if m: by_tag[m.group(1)] = i

for (kind, base), items in groups.items():
    tag = hashlib.sha1((kind + "|" + base).encode()).hexdigest()[:12]
    items.sort(key=lambda x: x[1].get("t", 0))
    devs = sorted({o.get("id", "?") for _, o in items})
    vers = sorted({o.get("v", "?") for _, o in items})
    sample = items[-1][1]
    lines = ["**%d lần** · %d máy · phiên bản %s" % (len(items), len(devs), ", ".join(vers)), ""]
    for _, o in items[-5:]:
        lines.append("- `%s` app=`%s` direct=%s sdk=%s dev=%s — %s" % (
            o.get("v"), o.get("app", "-"), o.get("direct", "-"), o.get("sdk"), o.get("dev"), (o.get("msg") or "")[:300]))
    if sample.get("detail"):
        lines += ["", "```", sample["detail"][:3000], "```"]
    text = "\n".join(lines)
    if tag in by_tag:
        gh("/issues/%d/comments" % by_tag[tag]["number"], "POST", {"body": text})
    else:
        title = "[auto-log] %s · %s" % (kind, base[:90])
        gh("/issues", "POST", {"title": title, "labels": ["auto-log"],
                               "body": "<!-- sig:%s -->\nTự động gom từ nhật ký lỗi của app.\n\n%s" % (tag, text)})
    print("ok", kind, base, len(items))

# xoa log da gom
req(db + "/logs.json?" + AUTHQ, "PATCH", {k: None for k in logs.keys()})
print("da xoa", len(logs), "log")
