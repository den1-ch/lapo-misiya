import fs from 'node:fs';
import http from 'node:http';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const DIST_DIR = path.resolve(__dirname, '..', 'ipad-app', 'dist');
const HOST = process.env.PLAYWRIGHT_HOST || '127.0.0.1';
const PORT = Number(process.env.PLAYWRIGHT_PORT || 4173);

const CLEAN_REDIRECTS = new Map([
  ['/index.html', '/'],
  ['/privacy.html', '/privacy'],
  ['/support.html', '/support'],
]);

const CLEAN_HTML_ROUTES = new Map([
  ['/', 'index.html'],
  ['/privacy', 'privacy.html'],
  ['/privacy/', 'privacy.html'],
  ['/support', 'support.html'],
  ['/support/', 'support.html'],
]);

const MIME_TYPES = {
  '.html': 'text/html; charset=utf-8',
  '.js': 'application/javascript; charset=utf-8',
  '.mjs': 'application/javascript; charset=utf-8',
  '.css': 'text/css; charset=utf-8',
  '.json': 'application/json; charset=utf-8',
  '.webmanifest': 'application/manifest+json; charset=utf-8',
  '.svg': 'image/svg+xml',
  '.png': 'image/png',
  '.jpg': 'image/jpeg',
  '.jpeg': 'image/jpeg',
  '.webp': 'image/webp',
  '.ico': 'image/x-icon',
  '.m4a': 'audio/mp4',
  '.wav': 'audio/wav',
  '.txt': 'text/plain; charset=utf-8',
};

if (!fs.existsSync(path.join(DIST_DIR, 'index.html'))) {
  console.error(`Missing prod build at ${DIST_DIR}. Run "cd ipad-app && npm run build" first.`);
  process.exit(1);
}

function resolveFilePath(pathname) {
  const cleanHtml = CLEAN_HTML_ROUTES.get(pathname);
  if (cleanHtml) return path.join(DIST_DIR, cleanHtml);
  const decoded = decodeURIComponent(pathname).replace(/^\/+/, '');
  const candidate = path.resolve(DIST_DIR, decoded);
  return candidate === DIST_DIR || candidate.startsWith(DIST_DIR + path.sep) ? candidate : null;
}

function getCacheControl(pathname, ext) {
  if (pathname === '/sw.js' || pathname === '/precache-manifest.json') {
    return 'no-cache, no-store, must-revalidate';
  }
  return ext === '.html' ? 'no-cache, must-revalidate' : 'public, max-age=3600';
}

const server = http.createServer((req, res) => {
  const method = req.method || 'GET';
  if (method !== 'GET' && method !== 'HEAD') {
    res.writeHead(405, { 'Content-Type': 'text/plain; charset=utf-8' });
    res.end('Method Not Allowed');
    return;
  }
  let parsedUrl;
  try {
    parsedUrl = new URL(req.url || '/', `http://${HOST}:${PORT}`);
  } catch {
    res.writeHead(400, { 'Content-Type': 'text/plain; charset=utf-8' });
    res.end('Bad Request');
    return;
  }

  const { pathname, search } = parsedUrl;
  const redirectTarget = CLEAN_REDIRECTS.get(pathname.toLowerCase());
  if (redirectTarget) {
    res.writeHead(308, { Location: `${redirectTarget}${search}`, 'Cache-Control': 'no-cache' });
    res.end();
    return;
  }

  const filePath = resolveFilePath(pathname);
  if (!filePath || !fs.existsSync(filePath) || !fs.statSync(filePath).isFile()) {
    res.writeHead(404, { 'Content-Type': 'text/plain; charset=utf-8' });
    res.end('Not Found');
    return;
  }

  const ext = path.extname(filePath).toLowerCase();
  res.writeHead(200, {
    'Content-Type': MIME_TYPES[ext] || 'application/octet-stream',
    'Cache-Control': getCacheControl(pathname, ext),
    'X-Content-Type-Options': 'nosniff',
  });
  if (method === 'HEAD') return void res.end();
  fs.createReadStream(filePath).pipe(res);
});

server.listen(PORT, HOST, () => {
  console.log(`Static Cloudflare-like server listening on http://${HOST}:${PORT}`);
});
