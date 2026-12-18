import { describe, expect, it, vi } from 'vitest';
import { onRequest, type PingEnv, type PingRequest } from '../../../functions/api/ping';

function makeRequest(
  body: string | null,
  options?: {
    method?: string;
    headers?: Record<string, string>;
    cfCountry?: string;
    withoutReadableStream?: boolean;
  }
): PingRequest {
  const method = options?.method ?? 'POST';
  const rawHeaders = options?.headers ?? {
    Origin: 'https://read.orbitatomlab.com',
    'Sec-Fetch-Site': 'same-origin',
    'Content-Type': 'application/json',
  };
  const headerMap = new Map<string, string>();
  for (const [k, v] of Object.entries(rawHeaders)) {
    headerMap.set(k.toLowerCase(), v);
  }
  const serverHeaders = {
    get(name: string): string | null {
      return headerMap.get(name.toLowerCase()) ?? null;
    },
  };

  const encoder = new TextEncoder();
  const bodyBytes = body !== null && method !== 'GET' && method !== 'HEAD' ? encoder.encode(body) : new Uint8Array(0);
  const readableStream =
    options?.withoutReadableStream || method === 'GET' || method === 'HEAD' || body === null
      ? null
      : new ReadableStream<Uint8Array>({
          start(controller) {
            if (bodyBytes.byteLength > 0) {
              controller.enqueue(bodyBytes);
            }
            controller.close();
          },
        });

  return {
    method,
    headers: serverHeaders,
    body: readableStream,
    arrayBuffer: async () => bodyBytes.buffer.slice(bodyBytes.byteOffset, bodyBytes.byteOffset + bodyBytes.byteLength),
    cf: options?.cfCountry !== undefined ? { country: options.cfCountry } : undefined,
  } as unknown as PingRequest;
}

describe('Cloudflare Pages Function functions/api/ping.ts', () => {
  it.each(['GET', 'PUT', 'DELETE', 'OPTIONS', 'HEAD'])(
    'повертає 405 Method Not Allowed для %s',
    async (method) => {
      const writeDataPoint = vi.fn();
      const env: PingEnv = { ACTIVITY_AE: { writeDataPoint } };

      const res = await onRequest({
        request: makeRequest(null, { method }),
        env,
      });

      expect(res.status).toBe(405);
      expect(res.headers.get('Allow')).toBe('POST');
      expect(res.headers.get('Cache-Control')).toBe('no-store');
      expect(writeDataPoint).not.toHaveBeenCalled();
    }
  );

  it('записує анонімну точку в ACTIVITY_AE і повертає 204 для валідного POST', async () => {
    const writeDataPoint = vi.fn();
    const res = await onRequest({
      request: makeRequest(JSON.stringify({ mode: 'pwa', version: 'v6.5', count: 3 }), {
        cfCountry: 'ua',
      }),
      env: { ACTIVITY_AE: { writeDataPoint } },
    });

    expect(res.status).toBe(204);
    expect(res.headers.get('Cache-Control')).toBe('no-store');
    expect(writeDataPoint).toHaveBeenCalledTimes(1);
    expect(writeDataPoint).toHaveBeenCalledWith({
      blobs: ['open', 'pwa', 'v6.5', 'UA'],
      doubles: [3],
      indexes: ['open'],
    });
  });

  it('дозволяє запит лише з Sec-Fetch-Site: same-origin, фолбечить country -> XX і clamp count', async () => {
    const writeDataPoint = vi.fn();
    const res = await onRequest({
      request: makeRequest(JSON.stringify({ mode: 'web', version: 'bad version!!', count: 500 }), {
        headers: { 'Sec-Fetch-Site': 'same-origin' },
        cfCountry: 'invalid',
        withoutReadableStream: true,
      }),
      env: { ACTIVITY_AE: { writeDataPoint } },
    });

    expect(res.status).toBe(204);
    expect(writeDataPoint).toHaveBeenCalledWith({
      blobs: ['open', 'web', 'unknown', 'XX'],
      doubles: [100],
      indexes: ['open'],
    });
  });

  it('підтримує мінімальний clamp count (0 / -5 -> 1) і Origin без Sec-Fetch-Site', async () => {
    const writeDataPoint = vi.fn();
    const res = await onRequest({
      request: makeRequest(JSON.stringify({ mode: 'web', version: '6.5.0', count: -5 }), {
        headers: { Origin: 'https://read.orbitatomlab.com' },
      }),
      env: { ACTIVITY_AE: { writeDataPoint } },
    });

    expect(res.status).toBe(204);
    expect(writeDataPoint).toHaveBeenCalledWith({
      blobs: ['open', 'web', '6.5.0', 'XX'],
      doubles: [1],
      indexes: ['open'],
    });
  });

  it('відсіює запити з чужим Origin, cross-site або без обох заголовків (тихий 204)', async () => {
    const writeDataPoint = vi.fn();
    const cases = [
      {},
      { Origin: 'https://evil.example.com', 'Sec-Fetch-Site': 'same-origin' },
      { Origin: 'https://read.orbitatomlab.com', 'Sec-Fetch-Site': 'cross-site' },
      { 'Sec-Fetch-Site': 'cross-site' },
    ];

    for (const headers of cases) {
      const res = await onRequest({
        request: makeRequest(JSON.stringify({ mode: 'web', version: 'v6.5', count: 1 }), {
          headers,
        }),
        env: { ACTIVITY_AE: { writeDataPoint } },
      });
      expect(res.status).toBe(204);
      expect(res.headers.get('Cache-Control')).toBe('no-store');
    }

    expect(writeDataPoint).not.toHaveBeenCalled();
  });

  it('відсіює тіло > 256 байт, порожнє тіло, битий JSON та невалідні mode/count', async () => {
    const writeDataPoint = vi.fn();
    const env: PingEnv = { ACTIVITY_AE: { writeDataPoint } };
    const oversized = JSON.stringify({ mode: 'web', version: 'v6.5', count: 1, pad: 'x'.repeat(260) });

    const bodies: Array<string | null> = [
      null,
      '',
      oversized,
      '{bad json',
      '["array"]',
      JSON.stringify({ mode: 'desktop', version: 'v6.5', count: 1 }),
      JSON.stringify({ mode: 'web', version: 'v6.5', count: '1' }),
      JSON.stringify({ mode: 'web', version: 'v6.5', count: null }),
    ];

    for (const body of bodies) {
      const res = await onRequest({
        request: makeRequest(body),
        env,
      });
      expect(res.status).toBe(204);
    }

    const oversizedHeaderRes = await onRequest({
      request: makeRequest(JSON.stringify({ mode: 'web', version: 'v6.5', count: 1 }), {
        headers: {
          Origin: 'https://read.orbitatomlab.com',
          'Content-Length': '512',
        },
      }),
      env,
    });
    expect(oversizedHeaderRes.status).toBe(204);
    expect(writeDataPoint).not.toHaveBeenCalled();
  });

  it('завжди повертає 204 без 500, коли ACTIVITY_AE відсутній або кидає помилку', async () => {
    const missingBindingRes = await onRequest({
      request: makeRequest(JSON.stringify({ mode: 'pwa', version: 'v6.5', count: 1 })),
      env: {},
    });
    expect(missingBindingRes.status).toBe(204);
    expect(missingBindingRes.headers.get('Cache-Control')).toBe('no-store');

    const throwingRes = await onRequest({
      request: makeRequest(JSON.stringify({ mode: 'pwa', version: 'v6.5', count: 1 })),
      env: {
        ACTIVITY_AE: {
          writeDataPoint: () => {
            throw new Error('AE unavailable');
          },
        },
      },
    });
    expect(throwingRes.status).toBe(204);
    expect(throwingRes.headers.get('Cache-Control')).toBe('no-store');
  });
});
