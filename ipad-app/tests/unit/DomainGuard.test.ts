import { afterEach, describe, expect, it } from 'vitest';
import { enforceAllowedOrigin, isAllowedHost } from '../../src/engine/DomainGuard';

type HappyDomWindow = Window & {
  happyDOM?: { setURL(url: string): void };
  Capacitor?: { isNativePlatform?: () => boolean };
};

function setTestUrl(url: string): void {
  const win = window as unknown as HappyDomWindow;
  win.happyDOM?.setURL(url);
}

describe('DomainGuard (allowlist та антиклон-блокування)', () => {
  afterEach(() => {
    const win = window as unknown as HappyDomWindow;
    delete win.Capacitor;
    setTestUrl('http://localhost:8080/');
  });

  describe('isAllowedHost', () => {
    it.each([
      ['read.orbitatomlab.com', 'https:'],
      ['www.read.orbitatomlab.com', 'https:'],
      ['  READ.ORBITATOMLAB.COM  ', 'https:'],
      ['lapo-misiya.pages.dev', 'https:'],
      ['preview-123.lapo-misiya.pages.dev', 'https:'],
      ['localhost', 'http:'],
      ['127.0.0.1', 'http:'],
      ['[::1]', 'http:'],
      ['::1', 'http:'],
      ['', 'https:'],
      ['ipad-dev.local', 'https:'],
      ['10.0.1.25', 'http:'],
      ['192.168.1.42', 'https:'],
      ['172.16.0.1', 'http:'],
      ['172.31.255.10', 'http:'],
    ])('дозволяє офіційний, Pages або локальний хост %s (%s)', (host, protocol) => {
      expect(isAllowedHost(host, protocol)).toBe(true);
    });

    it.each([
      ['anything.invalid', 'capacitor:'],
      ['app.localhost', 'ionic:'],
      ['', 'file:'],
      ['blank', 'about:'],
      ['mirror.example.com', 'CAPACITOR:'],
    ])('дозволяє нативні протоколи Capacitor / Ionic / file / about (%s, %s)', (host, protocol) => {
      expect(isAllowedHost(host, protocol)).toBe(true);
    });

    it.each([
      ['pirate-mirror.example.com', 'https:'],
      ['read.orbitatomlab.com.evil.com', 'https:'],
      ['fake-lapo-misiya.pages.dev', 'https:'],
      ['orbitatomlab.org', 'https:'],
      ['172.32.0.1', 'https:'],
      ['8.8.8.8', 'https:'],
    ])('блокує сторонній публічний хост %s (%s)', (host, protocol) => {
      expect(isAllowedHost(host, protocol)).toBe(false);
    });
  });

  describe('enforceAllowedOrigin', () => {
    it('дозволяє запуск на офіційному домені read.orbitatomlab.com без зміни DOM', () => {
      setTestUrl('https://read.orbitatomlab.com/');
      const root = document.createElement('div');
      root.innerHTML = '<main id="app-content">ok</main>';

      expect(enforceAllowedOrigin(root)).toBe(true);
      expect(root.querySelector('#app-content')?.textContent).toBe('ok');
    });

    it('дозволяє запуск на прев’ю Cloudflare Pages (*.lapo-misiya.pages.dev) та localhost', () => {
      const root = document.createElement('div');

      setTestUrl('https://abc123.lapo-misiya.pages.dev/');
      expect(enforceAllowedOrigin(root)).toBe(true);

      setTestUrl('http://localhost:8080/');
      expect(enforceAllowedOrigin(root)).toBe(true);
      expect(root.innerHTML).toBe('');
    });

    it('дозволяє нативну платформу Capacitor незалежно від hostname', () => {
      setTestUrl('https://untrusted-webview.example.com/');
      (window as unknown as HappyDomWindow).Capacitor = { isNativePlatform: () => true };
      const root = document.createElement('div');

      expect(enforceAllowedOrigin(root)).toBe(true);
      expect(root.innerHTML).toBe('');
    });

    it('блокує чужий хост і рендерить картку з ™, copyright/DMCA та офіційним посиланням', () => {
      setTestUrl('https://clone-site.example.com/play');
      const root = document.createElement('div');

      const allowed = enforceAllowedOrigin(root);
      expect(allowed).toBe(false);

      const text = root.textContent || '';
      expect(text).toContain('Лапо-Місія™');
      expect(text).toContain('неавторизованому домені');
      expect(text).toContain('OrbitAtomLab');
      expect(text).toContain('© 2026 OrbitAtomLab • All rights reserved');

      const link = root.querySelector('a') as HTMLAnchorElement | null;
      expect(link).not.toBeNull();
      expect(link?.getAttribute('href')).toBe('https://read.orbitatomlab.com/');
      expect(link?.getAttribute('rel')).toBe('noopener noreferrer');
    });
  });
});
