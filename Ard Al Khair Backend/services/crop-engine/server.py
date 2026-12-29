import json
import logging
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

from run import VERSION, run


class CropHandler(BaseHTTPRequestHandler):
    def respond(self, status, data):
        body = json.dumps(data, ensure_ascii=False, allow_nan=False).encode()
        self.send_response(status)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def do_GET(self):
        if self.path == "/health":
            self.respond(200, {"version": VERSION})
        else:
            self.respond(404, {"error": "not_found"})

    def do_POST(self):
        if self.path != "/evaluate":
            self.respond(404, {"error": "not_found"})
            return
        try:
            size = int(self.headers.get("Content-Length", "0"))
            if not 0 < size <= 16384:
                self.respond(413, {"error": "invalid_body_size"})
                return
            data = json.loads(self.rfile.read(size))
        except (ValueError, UnicodeError):
            self.respond(400, {"error": "invalid_json"})
            return
        try:
            result = run(data)
        except (OSError, ValueError):
            logging.exception("Crop criteria could not be loaded")
            self.respond(503, {"error": "crop_model_unavailable"})
            return
        self.respond(200, result)


if __name__ == "__main__":
    ThreadingHTTPServer(("0.0.0.0", 8010), CropHandler).serve_forever()
