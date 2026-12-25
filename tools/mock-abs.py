# Minimal fake Audiobookshelf for UI testing only: users ann/bob with password "pw".
import json, uuid
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
USERS = {"ann": "u-ann", "bob": "u-bob"}
class H(BaseHTTPRequestHandler):
    def send(self, code, obj):
        b = json.dumps(obj).encode()
        self.send_response(code); self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(b))); self.end_headers(); self.wfile.write(b)
    def body(self):
        n = int(self.headers.get("Content-Length") or 0)
        return json.loads(self.rfile.read(n) or b"{}") if n else {}
    def user(self, name):
        return {"user": {"id": USERS[name], "username": name, "accessToken": "a-" + uuid.uuid4().hex, "refreshToken": "r-" + name + "-" + uuid.uuid4().hex}}
    def do_GET(self):
        if self.path == "/status": self.send(200, {"app": "audiobookshelf", "serverVersion": "2.38.0"})
        else: self.send(404, {})
    def do_POST(self):
        if self.path == "/login":
            b = self.body()
            if USERS.get(b.get("username")) and b.get("password") == "pw": self.send(200, self.user(b["username"]))
            else: self.send(401, {})
        elif self.path == "/auth/refresh":
            tok = self.headers.get("x-refresh-token", "")
            name = tok.split("-")[1] if tok.startswith("r-") else None
            if name in USERS: self.send(200, self.user(name))
            else: self.send(401, {})
        else: self.send(200, {})
    def log_message(self, *a): pass
ThreadingHTTPServer(("0.0.0.0", 13378), H).serve_forever()
