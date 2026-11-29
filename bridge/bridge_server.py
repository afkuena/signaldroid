#!/usr/bin/env python3
"""
SignalDroid -> MetaTrader 5 HTTP bridge.

Receives JSON order commands from the Android app over HTTP and drops them as
command files into the MT5 terminal's MQL5\\Files\\signals folder. The
SignalReceiverEA.mq5 Expert Advisor polls that folder and executes each order.

Run on the same Windows machine (or VPS) as the MT5 terminal:

    python bridge_server.py --token rahasia123 --port 8787

Then set the app's bridge URL to  http://<ip-pc>:8787  and the same token.

Endpoints
---------
GET  /health            -> {"status":"ok", ...}
POST /order             -> body as sent by the app (see below)
GET  /positions         -> open positions report (best effort)

POST /order JSON:
    {"token":"...","symbol":"XAUUSD","action":"BUY","lot":0.01,
     "sl":3320.5,"tp":3345.0,"comment":"SignalDroid #1"}
"""
import argparse
import json
import os
import sys
import time
from datetime import datetime
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

# ---------------------------------------------------------------------------
# Locate the MT5 data folder. Adjust if your terminal uses a custom path.
# Default: %APPDATA%\MetaQuotes\Terminal\<INSTANCE>\MQL5\Files
# ---------------------------------------------------------------------------
DEFAULT_TOKEN = "changeme"
CONFIG = {
    "token": DEFAULT_TOKEN,
    "mt5_files": None,     # resolved in main()
    "symbol_override": None,
}


def resolve_mt5_files(explicit: str | None) -> str:
    if explicit:
        return explicit
    appdata = os.environ.get("APPDATA", "")
    base = os.path.join(appdata, "MetaQuotes", "Terminal")
    if not os.path.isdir(base):
        return os.path.join(os.getcwd(), "MQL5", "Files")
    # Pick the most recently modified terminal instance that has MQL5\Files
    candidates = []
    for name in os.listdir(base):
        files_dir = os.path.join(base, name, "MQL5", "Files")
        if os.path.isdir(files_dir):
            candidates.append((os.path.getmtime(files_dir), files_dir))
    if not candidates:
        return os.path.join(base, "CURRENT", "MQL5", "Files")
    candidates.sort(reverse=True)
    return candidates[0][1]


def log(msg: str) -> None:
    print(f"[{datetime.now():%Y-%m-%d %H:%M:%S}] {msg}", flush=True)


def write_command(payload: dict) -> str:
    files_dir = CONFIG["mt5_files"]
    signals_dir = os.path.join(files_dir, "signals")
    os.makedirs(signals_dir, exist_ok=True)

    symbol = payload.get("symbol") or CONFIG["symbol_override"] or "XAUUSD"
    if CONFIG["symbol_override"]:
        symbol = CONFIG["symbol_override"]

    cmd = {
        "symbol": symbol,
        "action": str(payload.get("action", "")).upper(),
        "lot": float(payload.get("lot", 0.01)),
        "sl": float(payload.get("sl", 0.0)),
        "tp": float(payload.get("tp", 0.0)),
        "comment": str(payload.get("comment", "SignalDroid"))[:31],
    }
    if cmd["action"] not in ("BUY", "SELL"):
        raise ValueError("action must be BUY or SELL")

    # Microsecond filename keeps ordering and avoids collisions
    fname = f"cmd_{int(time.time() * 1_000_000)}.json"
    fpath = os.path.join(signals_dir, fname)
    tmp = fpath + ".tmp"
    with open(tmp, "w", encoding="ascii") as f:
        json.dump(cmd, f, separators=(",", ":"))
    os.replace(tmp, fpath)  # atomic on same volume
    log(f"Queued {cmd['action']} {cmd['lot']} {symbol} SL={cmd['sl']} TP={cmd['tp']} -> {fname}")
    return fname


class Handler(BaseHTTPRequestHandler):
    server_version = "SignalDroidBridge/1.0"

    def _send(self, code: int, obj: dict) -> None:
        body = json.dumps(obj).encode()
        self.send_response(code)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def _read_json(self) -> dict:
        length = int(self.headers.get("Content-Length", "0"))
        raw = self.rfile.read(length) if length else b"{}"
        return json.loads(raw.decode() or "{}")

    def do_GET(self) -> None:
        if self.path.rstrip("/") == "/health":
            self._send(200, {
                "status": "ok",
                "mt5_files": CONFIG["mt5_files"],
                "time": datetime.now().isoformat(),
            })
        else:
            self._send(404, {"status": "not_found", "path": self.path})

    def do_POST(self) -> None:
        if self.path.rstrip("/") != "/order":
            self._send(404, {"status": "not_found"})
            return
        try:
            payload = self._read_json()
        except Exception as exc:  # noqa: BLE001
            self._send(400, {"ok": False, "error": f"bad json: {exc}"})
            return

        if CONFIG["token"] and payload.get("token") != CONFIG["token"]:
            log("Rejected order: bad token")
            self._send(401, {"ok": False, "error": "invalid token"})
            return

        try:
            fname = write_command(payload)
        except Exception as exc:  # noqa: BLE001
            log(f"Order error: {exc}")
            self._send(400, {"ok": False, "error": str(exc)})
            return

        self._send(200, {"ok": True, "queued": fname})

    def log_message(self, fmt: str, *args) -> None:  # quieter default logging
        log(f"{self.address_string()} {fmt % args}")


def main() -> None:
    parser = argparse.ArgumentParser(description="SignalDroid MT5 HTTP bridge")
    parser.add_argument("--host", default="0.0.0.0", help="bind address (default 0.0.0.0)")
    parser.add_argument("--port", type=int, default=8787)
    parser.add_argument("--token", default=DEFAULT_TOKEN, help="shared secret; must match the app")
    parser.add_argument("--mt5-files", default=None,
                        help="path to ...\\MQL5\\Files (auto-detected if omitted)")
    parser.add_argument("--symbol", default=None, help="force a symbol, e.g. XAUUSDm")
    args = parser.parse_args()

    CONFIG["token"] = args.token
    CONFIG["mt5_files"] = resolve_mt5_files(args.mt5_files)
    CONFIG["symbol_override"] = args.symbol

    if not os.path.isdir(CONFIG["mt5_files"]):
        log(f"WARNING: MT5 Files folder not found: {CONFIG['mt5_files']}")
        log("         The EA must be running at least once to create it.")

    log(f"MT5 Files folder: {CONFIG['mt5_files']}")
    log(f"Listening on http://{args.host}:{args.port}  (token set: {bool(args.token)})")
    if args.token == DEFAULT_TOKEN:
        log("WARNING: default token in use — change it with --token")

    server = ThreadingHTTPServer((args.host, args.port), Handler)
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        log("Shutting down.")
        server.shutdown()


if __name__ == "__main__":
    main()
