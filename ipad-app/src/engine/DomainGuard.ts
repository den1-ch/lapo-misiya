/**
 * Захист від несанкціонованого дзеркалювання (Domain Lock, Рівень 2 — `engine/`):
 * - Дозволяє офіційний домен `read.orbitatomlab.com`, Cloudflare Pages (`*.lapo-misiya.pages.dev`),
 *   локальну розробку (`localhost`, `127.0.0.1`, `*.local`, приватні LAN IP),
 *   нативний Capacitor (`capacitor:`, `ionic:`) та headless-тести (`jsc` / порожній hostname).
 * - На сторонніх публічних доменах (клонах) блокує запуск гри та показує чисту картку
 *   із посиланням на офіційну адресу `https://read.orbitatomlab.com/`.
 */

const OFFICIAL_URL = 'https://read.orbitatomlab.com/';

const ALLOWED_EXACT_HOSTS = new Set<string>([
  '',
  'read.orbitatomlab.com',
  'www.read.orbitatomlab.com',
  'lapo-misiya.pages.dev',
  'localhost',
  '127.0.0.1',
  '[::1]',
  '::1',
]);

const ALLOWED_PROTOCOLS = new Set<string>([
  'capacitor:',
  'ionic:',
  'file:',
  'about:',
]);

const PRIVATE_IPV4_RE =
  /^(?:10\.\d{1,3}\.\d{1,3}\.\d{1,3}|192\.168\.\d{1,3}\.\d{1,3}|172\.(?:1[6-9]|2\d|3[0-1])\.\d{1,3}\.\d{1,3})$/;

export function isAllowedHost(hostname: string, protocol: string): boolean {
  const normProto = (protocol || '').toLowerCase();
  if (ALLOWED_PROTOCOLS.has(normProto)) {
    return true;
  }

  const normHost = (hostname || '').trim().toLowerCase();
  if (ALLOWED_EXACT_HOSTS.has(normHost)) {
    return true;
  }
  if (normHost.endsWith('.lapo-misiya.pages.dev') || normHost.endsWith('.local')) {
    return true;
  }
  if (PRIVATE_IPV4_RE.test(normHost)) {
    return true;
  }
  return false;
}

export function enforceAllowedOrigin(container: HTMLElement): boolean {
  if (typeof window === 'undefined' || !window.location) {
    return true;
  }

  const cap = (window as unknown as { Capacitor?: { isNativePlatform?: () => boolean } }).Capacitor;
  if (cap && typeof cap.isNativePlatform === 'function' && cap.isNativePlatform()) {
    return true;
  }

  const hostname = window.location.hostname || '';
  const protocol = window.location.protocol || '';
  if (isAllowedHost(hostname, protocol)) {
    return true;
  }

  container.innerHTML = `
    <div style="
      width:100%;height:100%;display:flex;align-items:center;justify-content:center;
      padding:24px;background:linear-gradient(180deg,#7DD3FC 0%,#E0F2FE 55%,#FEF9C3 100%);
      font-family:ui-rounded,'SF Pro Rounded',-apple-system,sans-serif;text-align:center;color:#0C4A6E;
    ">
      <div style="
        max-width:460px;background:#FFFFFF;border-radius:30px;padding:30px 26px;
        border:4px solid #BAE6FD;box-shadow:0 20px 44px rgba(12,74,110,0.22);
      ">
        <div style="font-size:48px;line-height:1;margin-bottom:10px;">🐾</div>
        <h1 style="margin:0 0 10px 0;font-size:26px;font-weight:900;color:#0C4A6E;">Лапо-Місія™ — Офіційна версія</h1>
        <p style="margin:0 0 18px 0;font-size:16px;line-height:1.5;font-weight:700;color:#334155;">
          Ця копія запущена на неавторизованому домені. Безпечна безкоштовна версія гри
          «Лапо-Місія» від <strong>OrbitAtomLab</strong> доступна лише за офіційною адресою:
        </p>
        <a href="${OFFICIAL_URL}" rel="noopener noreferrer" style="
          display:inline-flex;align-items:center;justify-content:center;height:52px;padding:0 26px;
          border-radius:26px;background:linear-gradient(180deg,#4ADE80 0%,#10B981 55%,#059669 100%);
          color:#FFFFFF;font-size:18px;font-weight:900;text-decoration:none;
          box-shadow:0 6px 0 #047857;
        ">Перейти на read.orbitatomlab.com ➔</a>
        <div style="margin-top:16px;font-size:13px;font-weight:700;color:#64748B;">
          © 2026 OrbitAtomLab • All rights reserved
        </div>
      </div>
    </div>
  `;
  return false;
}
