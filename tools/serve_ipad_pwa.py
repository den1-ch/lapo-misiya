#!/usr/bin/env python3
"""
Універсальний локальний Wi-Fi сервер розгортання «Лапо-Місія» v3.0 для iPad Pro 10.5" (iPadOS 17):
- Dual-Stack IPv4 + IPv6 (`::` із IPV6_V6ONLY=0) — працює і за IP (`192.168.x.x`), і за Bonjour (`*.local`)!
- Автоматичний HTTP + HTTPS на одному порту (8080): якщо Safari на iPad сам перемикає адресу на `https://`,
  сервер автоматично відповідає по TLS замість розриву з'єднання!
- Логує кожне вхідне TCP-підключення з iPad у реальному часі для миттєвої діагностики Wi-Fi.
"""

import argparse
import base64
import datetime
import functools
import http.server
import json
import mimetypes
import shutil
import socket
import ssl
import subprocess
from pathlib import Path
from typing import Any, Dict, List, Optional, Tuple

REPO_ROOT = Path(__file__).resolve().parent.parent
IPAD_DIR = REPO_ROOT / "ipad-app"
DIST_DIR = IPAD_DIR / "dist"
CERTS_DIR = IPAD_DIR / ".certs"
LOGS_DIR = IPAD_DIR / ".logs"
BUG_REPORTS_DIR = REPO_ROOT / "bug-reports"


def detect_bonjour_hostname() -> Optional[str]:
    try:
        name = subprocess.check_output(
            ["/usr/sbin/scutil", "--get", "LocalHostName"],
            text=True,
            stderr=subprocess.DEVNULL,
        ).strip()
        if name:
            return f"{name}.local"
    except Exception:
        pass
    return None


def detect_lan_ips() -> List[str]:
    ips: List[str] = []
    try:
        out = subprocess.check_output(["/sbin/ifconfig"], text=True, stderr=subprocess.DEVNULL)
        for line in out.splitlines():
            stripped = line.strip()
            if stripped.startswith("inet "):
                parts = stripped.split()
                if len(parts) >= 2:
                    ip = parts[1]
                    if not ip.startswith("127.") and not ip.startswith("169.254."):
                        if ip not in ips:
                            ips.append(ip)
    except Exception:
        pass
    return ips


def ensure_local_https_certs(lan_ips: List[str], bonjour_host: Optional[str]) -> Tuple[Path, Path, Path]:
    CERTS_DIR.mkdir(parents=True, exist_ok=True)
    ca_key = CERTS_DIR / "tosia-rootCA.key"
    ca_pem = CERTS_DIR / "tosia-rootCA.pem"
    ca_cer = DIST_DIR / "tosia-ipad-rootCA.cer"
    srv_key = CERTS_DIR / "server.key"
    srv_csr = CERTS_DIR / "server.csr"
    srv_crt = CERTS_DIR / "server.crt"
    ext_cfg = CERTS_DIR / "san.cnf"

    ca_cfg = CERTS_DIR / "ca.cnf"
    ca_v3_marker = CERTS_DIR / ".ca_v3_ready"

    if not ca_key.exists() or not ca_pem.exists() or not ca_v3_marker.exists():
        ca_cfg.write_text(
            "[req]\n"
            "distinguished_name = req_dn\n"
            "x509_extensions = v3_ca\n"
            "prompt = no\n\n"
            "[req_dn]\n"
            "CN = LapoMisiya iPad Local CA\n"
            "O = PawReading\n\n"
            "[v3_ca]\n"
            "subjectKeyIdentifier = hash\n"
            "authorityKeyIdentifier = keyid:always,issuer\n"
            "basicConstraints = critical, CA:true\n"
            "keyUsage = critical, digitalSignature, cRLSign, keyCertSign\n",
            encoding="utf-8",
        )
        subprocess.run(
            [
                "/usr/bin/openssl",
                "req",
                "-x509",
                "-new",
                "-nodes",
                "-newkey",
                "rsa:2048",
                "-keyout",
                str(ca_key),
                "-sha256",
                "-days",
                "825",
                "-out",
                str(ca_pem),
                "-config",
                str(ca_cfg),
                "-extensions",
                "v3_ca",
            ],
            check=True,
            capture_output=True,
        )
        ca_v3_marker.write_text("ok\n", encoding="utf-8")

    san_entries = ["DNS.1 = localhost"]
    if bonjour_host:
        san_entries.append(f"DNS.2 = {bonjour_host}")
        san_entries.append(f"DNS.3 = {bonjour_host.lower()}")
    san_entries.append("IP.1 = 127.0.0.1")
    for idx, ip in enumerate(lan_ips, start=2):
        san_entries.append(f"IP.{idx} = {ip}")

    ext_cfg.write_text(
        "[v3_req]\n"
        "authorityKeyIdentifier=keyid,issuer\n"
        "basicConstraints=CA:FALSE\n"
        "keyUsage = digitalSignature, keyEncipherment\n"
        "extendedKeyUsage = serverAuth\n"
        "subjectAltName = @alt_names\n\n"
        "[alt_names]\n" + "\n".join(san_entries) + "\n",
        encoding="utf-8",
    )

    primary_cn = lan_ips[0] if lan_ips else (bonjour_host or "localhost")
    subprocess.run(
        [
            "/usr/bin/openssl",
            "req",
            "-new",
            "-nodes",
            "-newkey",
            "rsa:2048",
            "-keyout",
            str(srv_key),
            "-out",
            str(srv_csr),
            "-subj",
            f"/CN={primary_cn}/O=PawReading",
        ],
        check=True,
        capture_output=True,
    )
    subprocess.run(
        [
            "/usr/bin/openssl",
            "x509",
            "-req",
            "-in",
            str(srv_csr),
            "-CA",
            str(ca_pem),
            "-CAkey",
            str(ca_key),
            "-CAcreateserial",
            "-CAserial",
            str(CERTS_DIR / "tosia-rootCA.srl"),
            "-out",
            str(srv_crt),
            "-days",
            "397",
            "-sha256",
            "-extfile",
            str(ext_cfg),
            "-extensions",
            "v3_req",
        ],
        check=True,
        capture_output=True,
    )

    if DIST_DIR.exists():
        ca_cer.write_bytes(ca_pem.read_bytes())

    return srv_crt, srv_key, ca_cer


class DualStackPolyglotServer(http.server.ThreadingHTTPServer):
    """
    Приймає і IPv4, і IPv6 підключення (`::` з IPV6_V6ONLY=0) та автоматично розпізнає
    HTTP чи HTTPS (TLS ClientHello 0x16) на одному й тому самому порту!
    """

    address_family = socket.AF_INET6
    allow_reuse_address = True
    request_queue_size = 64
    daemon_threads = True

    def __init__(
        self,
        server_address: Tuple[str, int],
        RequestHandlerClass: Any,
        ssl_ctx: Optional[ssl.SSLContext],
    ) -> None:
        self.ssl_ctx = ssl_ctx
        super().__init__(server_address, RequestHandlerClass, bind_and_activate=False)
        try:
            self.socket.setsockopt(socket.IPPROTO_IPV6, socket.IPV6_V6ONLY, 0)
        except OSError:
            pass
        self.server_bind()
        self.server_activate()

    def process_request_thread(self, request: socket.socket, client_address: Any) -> None:
        """
        Виконуємо розпізнавання HTTP vs HTTPS (MSG_PEEK + TLS handshake) виключно у робочому потоці,
        а НЕ в головному циклі accept()/get_request(), щоб спекулятивні порожні TCP-з'єднання Safari
        ніколи не блокували завантаження SVG та аудіофайлів (регресія bug-20261122-160916).
        """
        client_host = (
            client_address[0].replace("::ffff:", "")
            if isinstance(client_address, tuple) and client_address
            else str(client_address)
        )
        conn: socket.socket = request
        try:
            conn.settimeout(8.0)
            first_byte = conn.recv(1, socket.MSG_PEEK)
            if not first_byte:
                self.shutdown_request(conn)
                return
            if first_byte == b"\x16" and self.ssl_ctx is not None:
                print(f"🔒 Вхідне HTTPS-з'єднання від {client_host}")
                conn = self.ssl_ctx.wrap_socket(conn, server_side=True)
            else:
                print(f"📲 Вхідне HTTP-з'єднання від {client_host}")
            conn.settimeout(20.0)
            super().process_request_thread(conn, client_address)
        except ssl.SSLError as exc:
            print(
                f"⚠️ TLS-попередження від {client_host} ({exc.reason}) — "
                "натисніть у Safari «Детальніше ➔ Відвідати цей вебсайт» або використайте http://"
            )
            self.shutdown_request(conn)
        except (TimeoutError, socket.timeout, ConnectionResetError, BrokenPipeError):
            self.shutdown_request(conn)
        except Exception:
            self.handle_error(conn, client_address)
            self.shutdown_request(conn)


class IPadPwaHandler(http.server.SimpleHTTPRequestHandler):
    extensions_map = {
        **mimetypes.types_map,
        ".webmanifest": "application/manifest+json; charset=utf-8",
        ".json": "application/json; charset=utf-8",
        ".js": "application/javascript; charset=utf-8",
        ".css": "text/css; charset=utf-8",
        ".svg": "image/svg+xml; charset=utf-8",
        ".webp": "image/webp",
        ".m4a": "audio/mp4",
        ".wav": "audio/wav",
        ".png": "image/png",
        ".cer": "application/x-x509-ca-cert",
    }

    def end_headers(self) -> None:
        clean_path = self.path.split("?", 1)[0]
        if clean_path.endswith(("sw.js", "precache-manifest.json", ".html", ".js", ".css", "/")):
            self.send_header("Cache-Control", "no-cache")
            self.send_header("Service-Worker-Allowed", "/")
        else:
            self.send_header("Cache-Control", "public, max-age=300")
        super().end_headers()

    def do_POST(self) -> None:
        clean_path = self.path.split("?", 1)[0]
        length = int(self.headers.get("Content-Length", "0") or "0")
        raw_body = self.rfile.read(min(length, 12 * 1024 * 1024)) if length > 0 else b"{}"

        if clean_path.endswith("/__qa/log"):
            try:
                LOGS_DIR.mkdir(parents=True, exist_ok=True)
                entry = json.loads(raw_body.decode("utf-8", errors="replace"))
                with (LOGS_DIR / "ipad-session.jsonl").open("a", encoding="utf-8") as fh:
                    fh.write(json.dumps(entry, ensure_ascii=False) + "\n")
                if entry.get("level") == "error":
                    print(f"🚨 [iPad Safari Error | {entry.get('screenId')}]: {entry.get('message')}")
            except Exception as exc:
                print(f"⚠️ Помилка запису QA-логу: {exc}")
            self._send_json(200, {"ok": True})
            return

        if clean_path.endswith("/__qa/report"):
            try:
                payload: Dict[str, Any] = json.loads(raw_body.decode("utf-8", errors="replace"))
                saved_dir = save_qa_bug_report(payload)
                print("\n" + "🐞" * 28)
                print(f"🐞 ОТРИМАНО БАГ-РЕПОРТ З iPad! Збережено у: {saved_dir.relative_to(REPO_ROOT)}")
                print(f"   • Екран: {payload.get('screenId')}  |  Категорія: {payload.get('category')}")
                if payload.get("tapPoint"):
                    tp = payload["tapPoint"]
                    print(f"   • Точка дотику: ({tp.get('x')}, {tp.get('y')})  |  Елемент: {payload.get('hitElement')}")
                if payload.get("note"):
                    print(f"   • Коментар: {payload.get('note')}")
                print("   👉 Просто напишіть агенту в чаті: «подивись останній баг»!")
                print("🐞" * 28 + "\n")
                self._send_json(200, {"ok": True, "dir": str(saved_dir.relative_to(REPO_ROOT))})
            except Exception as exc:
                print(f"⚠️ Помилка збереження баг-репорту: {exc}")
                self._send_json(500, {"ok": False, "error": str(exc)})
            return

        self._send_json(404, {"ok": False, "error": "Unknown endpoint"})

    def _send_json(self, status: int, data: Dict[str, Any]) -> None:
        encoded = json.dumps(data, ensure_ascii=False).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(encoded)))
        self.end_headers()
        self.wfile.write(encoded)


def save_qa_bug_report(payload: Dict[str, Any]) -> Path:
    stamp = datetime.datetime.now().strftime("%Y%m%d-%H%M%S")
    report_dir = BUG_REPORTS_DIR / f"bug-{stamp}"
    latest_dir = BUG_REPORTS_DIR / "latest"
    report_dir.mkdir(parents=True, exist_ok=True)

    data_url = str(payload.get("screenshotDataUrl") or "")
    has_png = False
    if data_url.startswith("data:image/png;base64,"):
        b64 = data_url.split(",", 1)[1]
        (report_dir / "screenshot.png").write_bytes(base64.b64decode(b64))
        has_png = True

    clean_meta = {k: v for k, v in payload.items() if k != "screenshotDataUrl"}
    (report_dir / "report.json").write_text(
        json.dumps(clean_meta, ensure_ascii=False, indent=2) + "\n",
        encoding="utf-8",
    )

    tp = clean_meta.get("tapPoint")
    hit = clean_meta.get("hitElement")
    crumbs = clean_meta.get("breadcrumbs") or []
    summary_lines = [
        f"# 🐞 Баг-репорт з iPad ({stamp})",
        "",
        f"- **Екран:** `{clean_meta.get('screenId')}`",
        f"- **Категорія:** {clean_meta.get('category')}",
        f"- **Коментар користувача:** {clean_meta.get('note') or '—'}",
        f"- **Розмір вікна (Viewport):** `{clean_meta.get('viewport')}`",
        f"- **Точка дотику на екрані 🎯:** `{tp}`",
        f"- **DOM-елемент під пальцем:** `{hit}`",
        f"- **Service Worker активний:** `{clean_meta.get('swActive')}`",
        f"- **Скріншот:** {'`screenshot.png`' if has_png else 'відсутній'}",
        "",
        "## Останні події / помилки (Breadcrumbs)",
        "```json",
        json.dumps(crumbs[-15:], ensure_ascii=False, indent=2),
        "```",
        "",
    ]
    (report_dir / "SUMMARY.md").write_text("\n".join(summary_lines), encoding="utf-8")

    if latest_dir.exists():
        shutil.rmtree(latest_dir)
    shutil.copytree(report_dir, latest_dir)
    return report_dir


def main() -> None:
    parser = argparse.ArgumentParser(description="Сервер розгортання Лапо-Місія v3.0 для iPad Pro 10.5\"")
    parser.add_argument("--port", type=int, default=0, help="Порт (за замовчуванням 8080, або 8443 з --https)")
    parser.add_argument("--https", action="store_true", help="Режим пріоритетного HTTPS (порт 8443 за замовчуванням)")
    parser.add_argument("--no-build", action="store_true", help="Не запускати попередню збірку build_ipad_pwa.py")
    args = parser.parse_args()

    if not args.no_build or not DIST_DIR.exists():
        subprocess.run(["python3", str(REPO_ROOT / "tools" / "build_ipad_pwa.py"), "--lan-dev"], check=True)

    port = args.port if args.port > 0 else (8443 if args.https else 8080)
    lan_ips = detect_lan_ips()
    bonjour_host = detect_bonjour_hostname()

    ssl_ctx: Optional[ssl.SSLContext] = None
    try:
        crt_path, key_path, _ = ensure_local_https_certs(lan_ips, bonjour_host)
        ssl_ctx = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
        ssl_ctx.load_cert_chain(certfile=str(crt_path), keyfile=str(key_path))
    except Exception:
        ssl_ctx = None

    handler = functools.partial(IPadPwaHandler, directory=str(DIST_DIR))
    httpd = DualStackPolyglotServer(("::", port), handler, ssl_ctx)

    primary_ip = lan_ips[0] if lan_ips else "localhost"
    scheme = "https" if args.https else "http"
    print("\n" + "=" * 74)
    print("🐾 «Лапо-Місія» v3.0 (Цуценя Тося) — Сервер для iPad Pro 10.5\" АКТИВНИЙ!")
    print("=" * 74)
    if lan_ips:
        for ip in lan_ips:
            print(f"👉 Швидкий вхід (HTTP):     http://{ip}:{port}/")
            print(f"👉 Із кнопкою 🐞 Баг (QA):   http://{ip}:{port}/?qa=1")
            if ssl_ctx is not None:
                print(f"👉 Офлайн-режим (HTTPS):    https://{ip}:{port}/")
    if bonjour_host:
        print(f"👉 За назвою Mac:         http://{bonjour_host.lower()}:{port}/")

    if args.https and lan_ips:
        print(
            f"\n✈️ Покроково для 100% Офлайн-кешу (Авіарежим) на iPad:\n"
            f"   1. У Safari на iPad відкрийте (через звичайний http://):\n"
            f"      http://{primary_ip}:{port}/tosia-ipad-rootCA.cer\n"
            f"   2. Натисніть «Дозволити», потім у Параметрах iPad:\n"
            f"      • Параметри ➔ Загальні ➔ VPN і керування пристроєм ➔ Встановити «LapoMisiya iPad Local CA»\n"
            f"      • Параметри ➔ Загальні ➔ Про пристрій ➔ Параметри довіри сертифікатів ➔ Увімкнути перемикач!\n"
            f"   3. Тепер відкрийте  https://{primary_ip}:{port}/  ➔ Поділитися ➔ На Початковий екран!"
        )
    print("\nОчікую підключення з вашого iPad (тут одразу з'явиться лог 📲 або 🔒)...\n")

    try:
        httpd.serve_forever()
    except KeyboardInterrupt:
        print("\nЗупинено.")


if __name__ == "__main__":
    main()
