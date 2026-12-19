/**
 * Cloudflare Pages Function: `POST /api/ping`
 *
 * Повністю анонімний 1st-party лічильник відкриттів Web / PWA (`https://read.orbitatomlab.com`).
 * - Без `_middleware.ts`, `wrangler.toml` і `_routes.json`.
 * - Без cookies, IP-адрес, User-Agent, deviceId чи даних про навчальний прогрес.
 * - Пише агреговані точки в `env.ACTIVITY_AE` (Cloudflare Workers Analytics Engine), якщо binding налаштовано.
 * - На будь-який `POST` (уключно з відфільтрованим спамом або відсутнім binding) завжди повертає `204 No Content`.
 */

const ALLOWED_ORIGIN = 'https://read.orbitatomlab.com';
const MAX_BODY_BYTES = 256;
const MIN_COUNT = 1;
const MAX_COUNT = 100;
const VERSION_RE = /^[A-Za-z0-9._-]{1,16}$/;
const COUNTRY_RE = /^[A-Za-z]{2}$/;
const ALLOWED_SOURCES = new Set<string>(['facebook', 'youtube', 'other', 'direct']);

type ActivityMode = 'pwa' | 'web';
type ActivityVisitor = 'new' | 'existing' | '';
type ActivitySource = 'facebook' | 'youtube' | 'other' | 'direct' | '';

interface AnalyticsEngineDataPoint {
  blobs?: string[];
  doubles?: number[];
  indexes?: string[];
}

interface AnalyticsEngineDataset {
  writeDataPoint(event?: AnalyticsEngineDataPoint): void;
}

export interface PingEnv {
  ACTIVITY_AE?: AnalyticsEngineDataset;
}

export interface PingRequest extends Request {
  cf?: {
    country?: string;
  };
}

export interface PingContext {
  request: PingRequest;
  env: PingEnv;
}

interface ParsedPingPayload {
  mode: ActivityMode;
  version: string;
  count: number;
  visitor: ActivityVisitor;
  source: ActivitySource;
}

function noContent(): Response {
  return new Response(null, {
    status: 204,
    headers: {
      'Cache-Control': 'no-store',
    },
  });
}

function methodNotAllowed(): Response {
  return new Response(null, {
    status: 405,
    headers: {
      Allow: 'POST',
      'Cache-Control': 'no-store',
    },
  });
}

function hasAllowedRequestHeaders(request: Request): boolean {
  const origin = request.headers.get('Origin');
  const fetchSite = request.headers.get('Sec-Fetch-Site');

  // Відсікаємо запити без жодного браузерного контексту походження
  if (!origin && !fetchSite) {
    return false;
  }
  if (origin !== null && origin !== ALLOWED_ORIGIN) {
    return false;
  }
  if (fetchSite !== null && fetchSite !== 'same-origin') {
    return false;
  }
  return true;
}

async function readBodyWithinLimit(request: Request, maxBytes: number): Promise<string | null> {
  const contentLengthHeader = request.headers.get('Content-Length');
  if (contentLengthHeader !== null) {
    const declaredLength = Number(contentLengthHeader);
    if (Number.isFinite(declaredLength) && declaredLength > maxBytes) {
      return null;
    }
  }

  if (request.body && typeof request.body.getReader === 'function') {
    const reader = request.body.getReader();
    const chunks: Uint8Array[] = [];
    let totalBytes = 0;

    try {
      while (true) {
        const { done, value } = await reader.read();
        if (done) break;
        if (!value || value.byteLength === 0) continue;
        totalBytes += value.byteLength;
        if (totalBytes > maxBytes) {
          await reader.cancel().catch(() => undefined);
          return null;
        }
        chunks.push(value);
      }
    } catch {
      return null;
    } finally {
      reader.releaseLock();
    }

    if (totalBytes === 0) {
      return null;
    }
    const merged = new Uint8Array(totalBytes);
    let offset = 0;
    for (const chunk of chunks) {
      merged.set(chunk, offset);
      offset += chunk.byteLength;
    }
    return new TextDecoder().decode(merged);
  }

  try {
    const buf = await request.arrayBuffer();
    if (buf.byteLength === 0 || buf.byteLength > maxBytes) {
      return null;
    }
    return new TextDecoder().decode(buf);
  } catch {
    return null;
  }
}

function parsePingPayload(rawText: string): ParsedPingPayload | null {
  let data: unknown;
  try {
    data = JSON.parse(rawText);
  } catch {
    return null;
  }

  if (!data || typeof data !== 'object' || Array.isArray(data)) {
    return null;
  }

  const record = data as Record<string, unknown>;
  const rawMode = record.mode;
  if (rawMode !== 'pwa' && rawMode !== 'web') {
    return null;
  }

  const rawCount = record.count;
  if (typeof rawCount !== 'number' || !Number.isFinite(rawCount)) {
    return null;
  }
  const clampedCount = Math.min(MAX_COUNT, Math.max(MIN_COUNT, Math.trunc(rawCount)));

  const rawVersion = typeof record.version === 'string' ? record.version.trim() : '';
  const version = VERSION_RE.test(rawVersion) ? rawVersion : 'unknown';

  let visitor: ActivityVisitor = '';
  const rawVisitor = record.visitor;
  if (rawVisitor !== undefined) {
    if (rawVisitor !== 'new' && rawVisitor !== 'existing') {
      return null;
    }
    visitor = rawVisitor;
  }

  let source: ActivitySource = '';
  if (visitor === 'new') {
    const rawSource = record.source;
    if (rawSource === undefined) {
      source = 'direct';
    } else if (typeof rawSource === 'string' && ALLOWED_SOURCES.has(rawSource)) {
      source = rawSource as ActivitySource;
    } else {
      return null;
    }
  }

  return {
    mode: rawMode,
    version,
    count: clampedCount,
    visitor,
    source,
  };
}

function resolveCountryCode(request: PingRequest): string {
  const rawCountry = request.cf && typeof request.cf.country === 'string' ? request.cf.country.trim() : '';
  if (COUNTRY_RE.test(rawCountry)) {
    return rawCountry.toUpperCase();
  }
  return 'XX';
}

export async function onRequest(context: PingContext): Promise<Response> {
  const { request, env } = context;
  if (request.method !== 'POST') {
    return methodNotAllowed();
  }

  if (!hasAllowedRequestHeaders(request)) {
    return noContent();
  }

  const rawBody = await readBodyWithinLimit(request, MAX_BODY_BYTES);
  if (rawBody === null) {
    return noContent();
  }

  const payload = parsePingPayload(rawBody);
  if (payload === null) {
    return noContent();
  }

  const dataset = env && env.ACTIVITY_AE;
  if (dataset && typeof dataset.writeDataPoint === 'function') {
    try {
      dataset.writeDataPoint({
        blobs: [
          'open',
          payload.mode,
          payload.version,
          resolveCountryCode(request),
          payload.visitor,
          payload.source,
        ],
        doubles: [payload.count],
        indexes: ['open'],
      });
    } catch {
      // Ніколи не повертаємо 500 через збій лічильника
    }
  }

  return noContent();
}
