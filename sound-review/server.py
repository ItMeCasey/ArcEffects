"""Serves the sound picker on this PC only and writes what is chosen to choices.json."""
import http.server
from pathlib import Path

HERE = Path(__file__).resolve().parent
PORT = 8837


class Handler(http.server.SimpleHTTPRequestHandler):
    def __init__(self, *args, **kwargs):
        super().__init__(*args, directory=str(HERE), **kwargs)

    def do_POST(self):
        if self.path != "/save" or self.headers.get("Host") != f"localhost:{PORT}":
            return self.send_error(404)
        (HERE / "choices.json").write_bytes(self.rfile.read(int(self.headers["Content-Length"])))
        self.send_response(204)
        self.end_headers()


http.server.ThreadingHTTPServer(("127.0.0.1", PORT), Handler).serve_forever()
