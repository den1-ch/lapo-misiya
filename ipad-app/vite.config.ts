import crypto from 'node:crypto';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { defineConfig, type Plugin } from 'vite';

const __dirname = path.dirname(fileURLToPath(import.meta.url));

const EXCLUDED_PRECACHE_NAMES = new Set([
  'sw.js',
  'precache-manifest.json',
  '_headers',
  '_redirects',
  'robots.txt',
  '.DS_Store',
]);

const EXCLUDED_PRECACHE_EXTS = new Set(['.cer', '.pem']);
const TEXT_HASH_EXTS = new Set(['.js', '.css', '.html', '.webmanifest', '.json']);

function collectFilesSorted(rootDir: string, currentDir = rootDir): string[] {
  const results: string[] = [];
  if (!fs.existsSync(currentDir)) return results;
  const entries = fs.readdirSync(currentDir, { withFileTypes: true }).sort((a, b) => a.name.localeCompare(b.name));
  for (const entry of entries) {
    const abs = path.join(currentDir, entry.name);
    if (entry.isDirectory()) {
      results.push(...collectFilesSorted(rootDir, abs));
    } else if (entry.isFile()) {
      results.push(abs);
    }
  }
  return results;
}

function pawPwaPrecachePlugin(outDirAbs: string): Plugin {
  return {
    name: 'paw-pwa-precache',
    apply: 'build',
    closeBundle() {
      const precacheUrls: string[] = ['./', './index.html'];
      const seen = new Set<string>(precacheUrls);
      const hasher = crypto.createHash('sha256');

      for (const absPath of collectFilesSorted(outDirAbs)) {
        const baseName = path.basename(absPath);
        const ext = path.extname(absPath).toLowerCase();
        if (EXCLUDED_PRECACHE_NAMES.has(baseName) || EXCLUDED_PRECACHE_EXTS.has(ext) || baseName.startsWith('.')) {
          continue;
        }
        const relPosix = path.relative(outDirAbs, absPath).split(path.sep).join('/');
        const relUrl = `./${relPosix}`;
        if (!seen.has(relUrl)) {
          seen.add(relUrl);
          precacheUrls.push(relUrl);
        }
        hasher.update(relUrl, 'utf8');
        if (TEXT_HASH_EXTS.has(ext)) {
          hasher.update(fs.readFileSync(absPath));
        } else {
          hasher.update(String(fs.statSync(absPath).size), 'utf8');
        }
      }

      const versionHash = hasher.digest('hex').slice(0, 10);
      const cacheVersion = `pawreading-v4-${versionHash}`;
      const precachePayload = {
        cacheVersion,
        totalFiles: precacheUrls.length,
        urls: precacheUrls,
      };

      fs.writeFileSync(
        path.join(outDirAbs, 'precache-manifest.json'),
        `${JSON.stringify(precachePayload, null, 2)}\n`,
        'utf8'
      );

      const swDistPath = path.join(outDirAbs, 'sw.js');
      if (!fs.existsSync(swDistPath)) {
        throw new Error(`paw-pwa-precache: відсутній ${swDistPath}`);
      }
      const swSource = fs.readFileSync(swDistPath, 'utf8');
      if (!swSource.includes('__CACHE_VERSION__')) {
        throw new Error('paw-pwa-precache: у dist/sw.js відсутній плейсхолдер __CACHE_VERSION__');
      }
      fs.writeFileSync(swDistPath, swSource.replaceAll('__CACHE_VERSION__', cacheVersion), 'utf8');
    },
  };
}

export default defineConfig(({ mode }) => {
  const enableQa = mode === 'development' || process.env.VITE_ENABLE_QA === '1';
  const outDirAbs = path.resolve(__dirname, 'dist');

  return {
    base: './',
    define: {
      __DEV_QA__: JSON.stringify(enableQa),
    },
    plugins: [pawPwaPrecachePlugin(outDirAbs)],
    server: {
      host: '0.0.0.0',
      port: 8080,
      strictPort: true,
    },
    build: {
      target: 'safari15',
      outDir: 'dist',
      assetsInlineLimit: 0,
      sourcemap: false,
      minify: 'esbuild',
    },
  };
});
