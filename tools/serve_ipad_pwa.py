#!/usr/bin/env python3
"""
Локальний Wi-Fi сервер розгортання «Лапо-Місія» v3.0 для iPad Pro 10.5" (iPadOS 17):
- Нуль зовнішніх залежностей (працює на вбудованому macOS Python 3 + /usr/bin/openssl)
- Автоматично збирає актуальний бандл `ipad-app/dist/` із спільних ресурсів `shared-assets/`
- Підтримує як миттєвий HTTP (`--port 8080`), так і HTTPS (`--https --port 8443`) із локальним
  кореневим сертифікатом `.cer` для 100% роботи Safari Service Worker в Авіарежимі ✈️!
"""

import argparse
import functools
import http.server
import mimetypes
import socket
import ssl
import subprocess
from pathlib import Path
from typing import List, Tuple

REPO_ROOT = Path(__file__).resolve().parent.parent
IPAD_DIR = REPO_ROOT / "ipad-app"
DIST_DIR = IPAD_DIR / "dist"
CERTS_DIR = IPAD_DIR / ".certs"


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

    if not ips:
        try:
            hostname_ip = socket.gethostbyname(socket.gethostname())
            if hostname_ip and not hostname_ip.startswith("127."):
                ips.append(hostname_ip)
        except Exception:
            pass
    return ips


def ensure_local_https_certs(lan_ips: List[str]) -> Tuple[Path, Path, Path]:
    """
    Генерує локальний Root CA (`tosia-ipad-rootCA.cer`) та серверний сертифікат із SAN для Mac IP,
    щоб iPadOS 17 дозволяла реєстрацію офлайн Service Worker через домашній Wi-Fi.
    """
    CERTS_DIR.mkdir(parents=True, exist_ok=True)
    ca_key = CERTS_DIR / "tosia-rootCA.key"
    ca_pem = CERTS_DIR / "tosia-rootCA.pem"
    ca_cer = DIST_DIR / "tosia-ipad-rootCA.cer"
    srv_key = CERTS_DIR / "server.key"
    srv_csr = CERTS_DIR / "server.csr"
    srv_crt = CERTS_DIR / "server.crt"
    ext_cfg = CERTS_DIR / "san.cnf"

    if not ca_key.exists() or not ca_pem.exists():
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
                "-subj",
                "/CN=LapoMisiya iPad Local CA/O=PawReading",
            ],
            check=True,
            capture_output=True,
        )

    san_entries = ["DNS.1 = localhost", "IP.1 = 127.0.0.1"]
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

    primary_cn = lan_ips[0] if lan_ips else "localhost"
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


class IPadPwaHandler(http.server.SimpleHTTPRequestHandler):
    extensions_map = {
        **mimetypes.types_map,
        ".webmanifest": "application/manifest+json; charset=utf-8",
        ".json": "application/json; charset=utf-8",
        ".js": "application/javascript; charset=utf-8",
        ".css": "text/css; charset=utf-8",
        ".svg": "image/svg+xml",
        ".m4a": "audio/mp4",
        ".wav": "audio/wav",
        ".png": "image/png",
        ".cer": "application/x-x509-ca-cert",
    }

    def end_headers(self) -> None:
        if self.path.endswith("sw.js") or self.path.endswith("precache-manifest.json"):
            self.send_header("Cache-Control", "no-cache")
            self.send_header("Service-Worker-Allowed", "/")
        else:
            self.send_header("Cache-Control", "public, max-age=60")
        super().end_headers()


def main() -> None:
    parser = argparse.ArgumentParser(description="Сервер розгортання Лапо-Місія v3.0 для iPad Pro 10.5\"")
    parser.add_argument("--port", type=int, default=0, help="Порт (за замовчуванням 8080 для HTTP або 8443 для HTTPS)")
    parser.add_argument("--https", action="store_true", help="Увімкнути локальний HTTPS для повної активації офлайн Service Worker у Safari")
    parser.add_argument("--no-build", action="store_true", help="Не запускати попередню збірку build_ipad_pwa.py")
    args = parser.parse_args()

    if not args.no_build or not DIST_DIR.exists():
        subprocess.run(["python3", str(REPO_ROOT / "tools" / "build_ipad_pwa.py")], check=True)

    port = args.port if args.port > 0 else (8443 if args.https else 8080)
    lan_ips = detect_lan_ips()
    scheme = "https" if args.https else "http"

    handler = functools.partial(IPadPwaHandler, directory=str(DIST_DIR))
    httpd = http.server.ThreadingHTTPServer(("0.0.0.0", port), handler)

    if args.https:
        crt_path, key_path, _ = ensure_local_https_certs(lan_ips)
        ssl_ctx = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
        ssl_ctx.load_cert_chain(certfile=str(crt_path), keyfile=str(key_path))
        httpd.socket = ssl_ctx.wrap_socket(httpd.socket, server_side=True)

    print("\n" + "=" * 72)
    print("🐾 «Лапо-Місія» v3.0 (Цуценя Тося) — Сервер для iPad Pro 10.5\" запущено!")
    print("=" * 72)
    if lan_ips:
        for ip in lan_ips:
            print(f"👉 Відкрийте в Safari на iPad:  {scheme}://{ip}:{port}/")
    else:
        print(f"👉 Локальна адреса на Mac:      {scheme}://localhost:{port}/")

    if args.https and lan_ips:
        print(
            f"\n✈️ Щоб гра працювала на iPad 100% в Авіарежимі (Service Worker):\n"
            f"   1. Спочатку раз завантажте профіль CA: http(s)://{lan_ips[0]}:{port}/tosia-ipad-rootCA.cer\n"
            f"   2. Увімкніть його в «Параметри ➔ Загальні ➔ VPN і керування пристроєм» та\n"
            f"      «Параметри ➔ Загальні ➔ Про пристрій ➔ Параметри довіри сертифікатів».\n"
            f"   3. Відкрийте {scheme}://{lan_ips[0]}:{port}/ у Safari ➔ Поділитися ➔ На Початковий екран!"
        )
    else:
        print(
            "\n💡 Підказка: додайте в Safari «Поділитися ➔ На Початковий екран», щоб отримати\n"
            "   іконку Тосі 167×167 pt і повноекранний 120Hz режим без панелі вкладок!"
        )
    print("\nНатисніть Ctrl+C для зупинки сервера.\n")

    try:
        httpd.serve_forever()
    except KeyboardInterrupt:
        print("\nЗупинено.")


if __name__ == "__main__":
    main()
