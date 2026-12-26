#!/usr/bin/env python3
"""A stand-in Audiobookshelf for trying the app and taking README screenshots.

    python3 -I tools/mock-abs.py                        # users only; everything else is 404
    python3 -I tools/mock-abs.py --upstream FILE        # also show a real library, see below

Fake users `ann` and `bob` (password `pw`) can sign in. With --upstream, the library, covers and other
data are fetched from a real server using the login in FILE (user name, password and server URL on
three lines, as in ~/.config/homeshelf-test-login). That login stays in this process; the app only ever sees
fake tokens. The real user name and host name are replaced in every text answer, so nothing that
identifies the real server or account reaches the app or the screenshots.
"""
import argparse, json, re, threading, urllib.error, urllib.request, uuid
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

FAKE_USERS = {"ann": "u-ann", "bob": "u-bob"}
FAKE_HOST = "10.0.2.2:13378"   # the host as seen from the emulator container
ARGS = None
UP = {"user": "", "password": "", "url": "", "host": "", "token": ""}
UP_LOCK = threading.Lock()


def upstream_login():
    body = json.dumps({"username": UP["user"], "password": UP["password"]}).encode()
    req = urllib.request.Request(UP["url"] + "/login", body, {"Content-Type": "application/json", "x-return-tokens": "true"})
    with urllib.request.urlopen(req, timeout=20) as r:
        UP["token"] = json.load(r)["user"]["accessToken"]


def upstream(method, path, body, headers):
    """Forward a request with the real token (logging in again if it was refused)."""
    for attempt in (0, 1):
        with UP_LOCK:
            if not UP["token"]:
                upstream_login()
            token = UP["token"]
        h = {k: v for k, v in headers.items() if k.lower() in ("range", "accept", "content-type")}
        h["Authorization"] = "Bearer " + token
        req = urllib.request.Request(UP["url"] + path, body or None, h, method=method)
        try:
            return urllib.request.urlopen(req, timeout=30)
        except urllib.error.HTTPError as e:
            if e.code == 401 and attempt == 0:
                with UP_LOCK:
                    UP["token"] = ""
                continue
            return e
    raise RuntimeError("unreachable")


def scrub(data, ctype):
    """Replace the real user name and host in text answers."""
    if not re.search(r"json|text|xml|mpegurl", ctype or ""):
        return data
    t = data.decode("utf-8", "replace")
    t = t.replace(UP["url"], "http://" + FAKE_HOST).replace(UP["host"], FAKE_HOST.split(":")[0])
    t = re.sub(re.escape(UP["user"]), "ann", t, flags=re.I)
    return t.encode()


def fake_stats():
    """Made-up listening stats (a five day streak and some public domain books), so no real history is ever shown."""
    import datetime
    today = datetime.date.today()
    minutes = [42, 18, 55, 0, 31, 12, 27]            # six days ago ... today
    days = {str(today - datetime.timedelta(days=6 - i)): m * 60 for i, m in enumerate(minutes) if m}
    for back in range(7, 40, 3):
        days[str(today - datetime.timedelta(days=back))] = 20 * 60
    books = [("The Gods of Mars", "Edgar Rice Burroughs", 27), ("A Princess of Mars", "Edgar Rice Burroughs", 12),
             ("Pride and Prejudice", "Jane Austen", 55), ("Frankenstein", "Mary Shelley", 31), ("Dracula", "Bram Stoker", 18)]
    now = int(datetime.datetime.now().timestamp() * 1000)
    return {"totalTime": 86400 * 3 + 5400, "today": 27 * 60, "days": days,
            "items": {f"fake{i}": {} for i in range(14)},
            "recentSessions": [{"id": f"s{i}", "displayTitle": t, "displayAuthor": a, "libraryItemId": "",
                                "timeListening": m * 60, "updatedAt": now - i * 86400000 * (1 if i < 3 else 2)}
                               for i, (t, a, m) in enumerate(books)]}


class H(BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"

    def send(self, code, obj):
        b = json.dumps(obj).encode()
        self.send_raw(code, b, "application/json")

    def send_raw(self, code, b, ctype, extra=None):
        self.send_response(code)
        self.send_header("Content-Type", ctype or "application/octet-stream")
        self.send_header("Content-Length", str(len(b)))
        for k, v in (extra or {}).items():
            self.send_header(k, v)
        self.end_headers()
        self.wfile.write(b)

    def body(self):
        n = int(self.headers.get("Content-Length") or 0)
        return self.rfile.read(n) if n else b""

    def user(self, name):
        return {"user": {"id": FAKE_USERS[name], "username": name, "accessToken": "a-" + uuid.uuid4().hex,
                         "refreshToken": "r-" + name + "-" + uuid.uuid4().hex}}

    def handle_any(self, method):
        raw = self.body()
        path = self.path
        if method == "GET" and path == "/status":
            return self.send(200, {"app": "audiobookshelf", "serverVersion": "2.38.0"})
        if method == "POST" and path == "/login":
            b = json.loads(raw or b"{}")
            if FAKE_USERS.get(b.get("username")) and b.get("password") == "pw":
                return self.send(200, self.user(b["username"]))
            return self.send(401, {})
        if method == "POST" and path == "/auth/refresh":
            tok = self.headers.get("x-refresh-token", "")
            name = tok.split("-")[1] if tok.startswith("r-") else None
            return self.send(200, self.user(name)) if name in FAKE_USERS else self.send(401, {})
        if method == "POST" and path == "/logout":
            return self.send(200, {})
        if method == "GET" and path.startswith("/api/me/listening-stats"):
            return self.send(200, fake_stats())
        if not UP["url"]:
            return self.send(404, {})
        try:
            r = upstream(method, path, raw, self.headers)
            data = r.read()
            ctype = r.headers.get("Content-Type", "")
            extra = {k: r.headers[k] for k in ("Content-Range", "Accept-Ranges") if r.headers.get(k)}
            self.send_raw(r.status if hasattr(r, "status") else r.code, scrub(data, ctype), ctype, extra)
        except Exception:
            self.send(502, {})

    def do_GET(self): self.handle_any("GET")
    def do_POST(self): self.handle_any("POST")
    def do_PATCH(self): self.handle_any("PATCH")
    def do_DELETE(self): self.handle_any("DELETE")
    def log_message(self, *a): pass


if __name__ == "__main__":
    ap = argparse.ArgumentParser()
    ap.add_argument("--upstream", help="file with user name, password and server URL on three lines")
    ap.add_argument("--port", type=int, default=13378)
    ARGS = ap.parse_args()
    if ARGS.upstream:
        lines = open(ARGS.upstream).read().split("\n")
        UP.update(user=lines[0].strip(), password=lines[1], url=lines[2].strip().rstrip("/"))
        UP["host"] = re.sub(r"^https?://", "", UP["url"])
        upstream_login()  # fail early if the login does not work
    ThreadingHTTPServer(("0.0.0.0", ARGS.port), H).serve_forever()
