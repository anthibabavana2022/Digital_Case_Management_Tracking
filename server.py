from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path


ROOT = Path(__file__).resolve().parent
ROUTES = {"/", "/splash", "/choose-role", "/login"}


class AppHandler(SimpleHTTPRequestHandler):
    def __init__(self, *args, **kwargs):
        super().__init__(*args, directory=str(ROOT), **kwargs)

    def do_GET(self):
        path = self.path.split("?", 1)[0].split("#", 1)[0]
        if path in ROUTES or path.startswith("/client/") or path.startswith("/advocate/") or path.startswith("/admin/"):
            self.path = "/index.html"
        super().do_GET()


if __name__ == "__main__":
    server = ThreadingHTTPServer(("127.0.0.1", 8080), AppHandler)
    print("Serving DCMS at http://127.0.0.1:8080")
    server.serve_forever()
