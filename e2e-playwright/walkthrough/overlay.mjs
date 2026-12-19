/**
 * Браузерний інжектований шар для автоматичного запису walkthrough-відео «Лапо-Місія»:
 * - Примусово вмикає Казкову Долину (storybook) у localStorage ще до завантаження додатку
 * - Перехоплює Web Audio вихід (AudioContext.destination → MediaStreamAudioDestinationNode → MediaRecorder)
 * - Малює плавний «палець» із золотою хвилею дотику, охайні українські підписи та фінальну картку
 */

export function buildWalkthroughInitScript(options = {}) {
  const captionsEnabled = options.captions !== false;
  const endCardUrl = options.endCardUrl || 'read.orbitatomlab.com';

  return `(() => {
    try {
      localStorage.setItem('paw_reading_valley_style_v1', 'storybook');
      localStorage.setItem('paw_reading_muted_v1', '0');
      localStorage.setItem('paw_reading_home_music_v1', '1');
    } catch (_) {}

    const CAPTIONS_ENABLED = ${JSON.stringify(captionsEnabled)};
    const END_CARD_URL = ${JSON.stringify(endCardUrl)};

    // --- 1. Перехоплення Web Audio API у реальному часі (всі звуки гри + адаптивна музика) ---
    let sharedAudioCtx = null;
    let mediaDest = null;
    let recorder = null;
    let recordedChunks = [];
    let audioCaptureStartedAt = 0;
    const hookedContexts = new WeakMap();

    function ensureAudioTap(ctx) {
      if (!ctx || typeof ctx.createMediaStreamDestination !== 'function') return null;
      let tap = hookedContexts.get(ctx);
      if (tap) return tap;
      try {
        const dest = ctx.createMediaStreamDestination();
        const masterGain = ctx.createGain();
        masterGain.gain.value = 1.0;
        masterGain.connect(dest);
        // Тихий keepalive-осцилятор, щоб MediaRecorder писав неперервний потік без провалів тиші
        const osc = ctx.createOscillator();
        const silentGain = ctx.createGain();
        silentGain.gain.value = 0.00002;
        osc.connect(silentGain);
        silentGain.connect(dest);
        osc.start();
        tap = { ctx, dest, masterGain };
        hookedContexts.set(ctx, tap);
        if (!sharedAudioCtx) {
          sharedAudioCtx = ctx;
          mediaDest = dest;
        }
        return tap;
      } catch (_) {
        return null;
      }
    }

    const origConnect = AudioNode.prototype.connect;
    AudioNode.prototype.connect = function (...args) {
      const result = origConnect.apply(this, args);
      try {
        const target = args[0];
        if (target && this.context && target === this.context.destination) {
          const tap = ensureAudioTap(this.context);
          if (tap && this !== tap.masterGain) {
            origConnect.call(this, tap.masterGain);
          }
        }
      } catch (_) {}
      return result;
    };

    function startAudioCapture() {
      if (recorder && recorder.state === 'recording') return audioCaptureStartedAt;
      if (!mediaDest) {
        const AudioCtx = window.AudioContext || window.webkitAudioContext;
        if (AudioCtx) {
          ensureAudioTap(new AudioCtx());
        }
      }
      if (!mediaDest || typeof MediaRecorder === 'undefined') return 0;
      recordedChunks = [];
      const preferredTypes = ['audio/webm;codecs=opus', 'audio/webm'];
      const mimeType = preferredTypes.find((t) => MediaRecorder.isTypeSupported(t)) || '';
      recorder = mimeType
        ? new MediaRecorder(mediaDest.stream, { mimeType, audioBitsPerSecond: 192000 })
        : new MediaRecorder(mediaDest.stream);
      recorder.ondataavailable = (ev) => {
        if (ev.data && ev.data.size > 0) recordedChunks.push(ev.data);
      };
      recorder.start(250);
      audioCaptureStartedAt = Date.now();
      return audioCaptureStartedAt;
    }

    function stopAudioCaptureBase64() {
      return new Promise((resolve) => {
        if (!recorder || recorder.state === 'inactive') {
          resolve({ base64: '', durationMs: 0 });
          return;
        }
        const durationMs = Math.max(0, Date.now() - audioCaptureStartedAt);
        recorder.onstop = () => {
          try {
            const blob = new Blob(recordedChunks, { type: recorder.mimeType || 'audio/webm' });
            const reader = new FileReader();
            reader.onloadend = () => {
              const dataUrl = String(reader.result || '');
              const idx = dataUrl.indexOf(',');
              resolve({ base64: idx >= 0 ? dataUrl.slice(idx + 1) : '', durationMs });
            };
            reader.onerror = () => resolve({ base64: '', durationMs });
            reader.readAsDataURL(blob);
          } catch (_) {
            resolve({ base64: '', durationMs });
          }
        };
        try {
          recorder.stop();
        } catch (_) {
          resolve({ base64: '', durationMs });
        }
      });
    }

    // --- 2. Візуальний оверлей: «палець» із дотиком, українські підписи та фінальна картка ---
    let layerEl = null;
    let fingerEl = null;
    let captionEl = null;
    let endCardEl = null;

    function ensureOverlay() {
      if (layerEl && layerEl.isConnected) return;
      const style = document.createElement('style');
      style.id = 'wt-overlay-style';
      style.textContent = \`
        #wt-overlay-layer {
          position: fixed;
          inset: 0;
          pointer-events: none;
          z-index: 999999;
          font-family: "SF Pro Rounded", "Nunito", -apple-system, BlinkMacSystemFont, "Segoe UI", sans-serif;
        }
        #wt-finger {
          position: fixed;
          left: -80px;
          top: -80px;
          width: 44px;
          height: 44px;
          margin-left: -22px;
          margin-top: -22px;
          border-radius: 50%;
          background: radial-gradient(circle at 35% 35%, rgba(255,255,255,0.96), rgba(251,191,36,0.78));
          border: 3px solid rgba(255,255,255,0.95);
          box-shadow: 0 6px 20px rgba(120,53,15,0.34), 0 0 0 6px rgba(251,191,36,0.22);
          opacity: 0;
          transform: scale(1);
          transition: opacity 180ms ease, transform 120ms ease;
        }
        #wt-finger.is-visible { opacity: 1; }
        #wt-finger.is-pressed { transform: scale(0.82); }
        .wt-ripple {
          position: fixed;
          width: 26px;
          height: 26px;
          margin-left: -13px;
          margin-top: -13px;
          border-radius: 50%;
          border: 4px solid #FBBF24;
          box-shadow: 0 0 18px rgba(251,191,36,0.75);
          animation: wtRippleOut 520ms cubic-bezier(0.22, 1, 0.36, 1) forwards;
        }
        @keyframes wtRippleOut {
          0% { transform: scale(0.6); opacity: 0.95; }
          100% { transform: scale(3.2); opacity: 0; }
        }
        #wt-caption {
          position: fixed;
          left: 50%;
          top: 14px;
          transform: translateX(-50%) translateY(-10px);
          background: rgba(15, 23, 42, 0.80);
          backdrop-filter: blur(10px);
          -webkit-backdrop-filter: blur(10px);
          color: #FFFFFF;
          padding: 9px 22px;
          border-radius: 999px;
          border: 1.5px solid rgba(255, 255, 255, 0.28);
          box-shadow: 0 10px 28px rgba(15, 23, 42, 0.30);
          text-align: center;
          opacity: 0;
          transition: opacity 260ms ease, transform 260ms ease;
          max-width: 52vw;
        }
        #wt-caption.is-visible {
          opacity: 1;
          transform: translateX(-50%) translateY(0);
        }
        #wt-caption.pos-bottom-center {
          top: auto;
          bottom: 18px;
          left: 50%;
          right: auto;
        }
        #wt-caption.pos-top-right {
          top: 84px;
          bottom: auto;
          left: auto;
          right: 22px;
          transform: translateY(-10px);
          text-align: right;
          max-width: 38vw;
        }
        #wt-caption.pos-top-right.is-visible {
          transform: translateY(0);
        }
        #wt-caption .wt-cap-title {
          font-size: 19px;
          font-weight: 800;
          letter-spacing: 0.2px;
          line-height: 1.22;
        }
        #wt-caption .wt-cap-sub {
          font-size: 14px;
          font-weight: 600;
          color: #FDE68A;
          margin-top: 2px;
          line-height: 1.2;
        }
        #wt-endcard {
          position: fixed;
          inset: 0;
          display: flex;
          flex-direction: column;
          align-items: center;
          justify-content: center;
          background: radial-gradient(circle at 50% 38%, rgba(56, 189, 248, 0.88), rgba(15, 23, 42, 0.94));
          backdrop-filter: blur(12px);
          -webkit-backdrop-filter: blur(12px);
          color: #FFFFFF;
          text-align: center;
          opacity: 0;
          transition: opacity 480ms ease;
        }
        #wt-endcard.is-visible { opacity: 1; }
        .wt-end-card-box {
          background: rgba(255, 255, 255, 0.12);
          border: 2px solid rgba(255, 255, 255, 0.3);
          border-radius: 32px;
          padding: 36px 56px;
          box-shadow: 0 24px 64px rgba(15, 23, 42, 0.45);
          max-width: 780px;
        }
        .wt-end-badge {
          display: inline-block;
          background: #FBBF24;
          color: #78350F;
          font-weight: 900;
          font-size: 16px;
          padding: 6px 18px;
          border-radius: 999px;
          margin-bottom: 14px;
        }
        .wt-end-title {
          font-size: 56px;
          font-weight: 900;
          letter-spacing: 0.5px;
          margin: 0 0 8px 0;
          text-shadow: 0 4px 18px rgba(15, 23, 42, 0.35);
        }
        .wt-end-sub {
          font-size: 24px;
          font-weight: 700;
          color: #FEF3C7;
          margin: 0 0 22px 0;
        }
        .wt-end-pills {
          display: flex;
          gap: 12px;
          justify-content: center;
          flex-wrap: wrap;
          margin-bottom: 24px;
        }
        .wt-end-pill {
          background: rgba(15, 23, 42, 0.45);
          border: 1.5px solid rgba(255, 255, 255, 0.25);
          border-radius: 999px;
          padding: 8px 18px;
          font-size: 17px;
          font-weight: 700;
        }
        .wt-end-url {
          display: inline-block;
          background: #FFFFFF;
          color: #0369A1;
          font-size: 24px;
          font-weight: 900;
          padding: 12px 30px;
          border-radius: 999px;
          box-shadow: 0 10px 26px rgba(15, 23, 42, 0.3);
        }
      \`;
      document.head.appendChild(style);

      layerEl = document.createElement('div');
      layerEl.id = 'wt-overlay-layer';

      fingerEl = document.createElement('div');
      fingerEl.id = 'wt-finger';
      layerEl.appendChild(fingerEl);

      captionEl = document.createElement('div');
      captionEl.id = 'wt-caption';
      captionEl.innerHTML = '<div class="wt-cap-title"></div><div class="wt-cap-sub"></div>';
      layerEl.appendChild(captionEl);

      endCardEl = document.createElement('div');
      endCardEl.id = 'wt-endcard';
      endCardEl.innerHTML = \`
        <div class="wt-end-card-box">
          <div class="wt-end-badge">🐾 Український Буквар · 3–6 років</div>
          <h2 class="wt-end-title">Лапо-Місія</h2>
          <p class="wt-end-sub">Вчимося читати по складах із Цуценям Тосею</p>
          <div class="wt-end-pills">
            <span class="wt-end-pill">🎮 5 міні-ігор + Альбом</span>
            <span class="wt-end-pill">✈️ 100% офлайн</span>
            <span class="wt-end-pill">🛡️ Без реклами</span>
          </div>
          <div class="wt-end-url">\${END_CARD_URL}</div>
        </div>
      \`;
      layerEl.appendChild(endCardEl);
      document.body.appendChild(layerEl);
    }

    window.__walkthrough = {
      startAudioCapture,
      stopAudioCaptureBase64,
      moveFinger(x, y, pressed) {
        ensureOverlay();
        fingerEl.style.left = x + 'px';
        fingerEl.style.top = y + 'px';
        fingerEl.classList.add('is-visible');
        fingerEl.classList.toggle('is-pressed', Boolean(pressed));
      },
      hideFinger() {
        ensureOverlay();
        fingerEl.classList.remove('is-visible', 'is-pressed');
      },
      tapRipple(x, y) {
        ensureOverlay();
        const r = document.createElement('div');
        r.className = 'wt-ripple';
        r.style.left = x + 'px';
        r.style.top = y + 'px';
        layerEl.appendChild(r);
        setTimeout(() => r.remove(), 560);
      },
      showCaption(title, sub, pos) {
        if (!CAPTIONS_ENABLED) return;
        ensureOverlay();
        captionEl.classList.remove('pos-top-center', 'pos-bottom-center', 'pos-top-right');
        captionEl.classList.add('pos-' + (pos || 'top-center'));
        captionEl.querySelector('.wt-cap-title').textContent = title || '';
        const subEl = captionEl.querySelector('.wt-cap-sub');
        subEl.textContent = sub || '';
        subEl.style.display = sub ? 'block' : 'none';
        captionEl.classList.add('is-visible');
      },
      hideCaption() {
        if (!captionEl) return;
        captionEl.classList.remove('is-visible');
      },
      showEndCard() {
        ensureOverlay();
        if (captionEl) captionEl.classList.remove('is-visible');
        if (fingerEl) fingerEl.classList.remove('is-visible', 'is-pressed');
        endCardEl.classList.add('is-visible');
      },
    };
  })();`;
}
