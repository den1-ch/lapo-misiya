/**
 * SVG-станція «Галявина пам’яті» («Пам’ять») для мапи Долини Пригод (Рівень 3 — views/).
 * - Без зовнішніх URL та без імпортів Рівня 4 (ScreenRouter) — повна відповідність Kids Policy TS
 * - Розміщується на вільній сонячній галявині внизу по центру (cx=518, cy=488) між Містком та Альбомом
 */

export const MEMORY_STATION_COPY = {
  key: 'memory',
  order: 4,
  title: 'Галявина пам’яті',
  shortTitle: 'Пам’ять',
  icon: '🃏',
  skill: 'Читання слів і пошук пар (Слово ↔ Картинка)',
  desc: 'Відкривай картки на сонячному столику, читай слово по складах і знаходь парну картинку разом із Тосею!',
  speech: 'Шукаймо веселі пари!',
  stars: '⭐⭐⭐',
  reward: '+1 ⭐ / пара',
  accent: '#14B8A6',
  btnLabel: 'Грати!',
  t: 0.64,
} as const;

export function getMemoryStationSvgMarkup(): string {
  return `
        <!-- СТАНЦІЯ 5: ГАЛЯВИНА ПАМ’ЯТІ (Сонячний столик із парними картками) -->
        <g id="station-memory" class="station-node" data-station="memory" filter="url(#softShadow)" role="button" tabindex="0" aria-label="Галявина пам’яті">
          <circle class="station-hitarea" cx="518" cy="492" r="90" fill="#FFFFFF" opacity="0.001" style="pointer-events:all;" />
          <circle class="station-ring pulse-halo" cx="518" cy="488" r="56" fill="none" stroke="#FEF3C7" stroke-width="4" opacity="0" />

          <!-- Затишний круглий килимок на траві -->
          <ellipse cx="518" cy="516" rx="68" ry="20" fill="#FEF3C7" stroke="#F59E0B" stroke-width="2.5" opacity="0.95" />
          <ellipse cx="518" cy="516" rx="54" ry="14" fill="#FDE68A" stroke="#FBBF24" stroke-width="1.5" stroke-dasharray="6 5" />

          <!-- Маленький дерев'яний столик -->
          <g transform="translate(466, 444)">
            <rect x="24" y="54" width="9" height="22" rx="4" fill="#92400E" />
            <rect x="71" y="54" width="9" height="22" rx="4" fill="#92400E" />
            <ellipse cx="52" cy="54" rx="46" ry="13" fill="#B45309" />
            <ellipse cx="52" cy="49" rx="46" ry="12" fill="#F59E0B" stroke="#FEF3C7" stroke-width="2" />

            <!-- Ліва картка (блакитна сорочка з лапкою Тосі) -->
            <g transform="translate(14, 0) rotate(-9 22 26)">
              <rect x="0" y="0" width="44" height="54" rx="9" fill="#0284C7" />
              <rect x="2" y="2" width="40" height="48" rx="7" fill="#38BDF8" stroke="#FFFFFF" stroke-width="2.5" />
              <circle cx="22" cy="29" r="7.5" fill="#FEF3C7" />
              <circle cx="13.5" cy="19" r="3.4" fill="#FEF3C7" />
              <circle cx="22" cy="16" r="3.6" fill="#FEF3C7" />
              <circle cx="30.5" cy="19" r="3.4" fill="#FEF3C7" />
            </g>

            <!-- Права картка (кремова з Букварним словом / лагідною іскоркою) -->
            <g transform="translate(48, 2) rotate(9 22 26)">
              <rect x="0" y="0" width="44" height="54" rx="9" fill="#0D9488" />
              <rect x="2" y="2" width="40" height="48" rx="7" fill="#FFFBEB" stroke="#FFFFFF" stroke-width="2.5" />
              <text x="22" y="28" text-anchor="middle" font-size="14" font-weight="900" fill="#1D4ED8">К<tspan fill="#E11D48">І</tspan>Т</text>
              <path d="M 10 35 Q 22 43 34 35" fill="none" stroke="#FB7185" stroke-width="2.8" stroke-linecap="round" />
            </g>

            <!-- Золоті іскри радості -->
            <circle cx="8" cy="6" r="3.2" fill="#FDE047" />
            <circle cx="96" cy="10" r="3.5" fill="#FEF08A" />
            <circle cx="52" cy="-5" r="2.8" fill="#FFFFFF" />
          </g>

          <!-- Табличка станції -->
          <g transform="translate(518, 548)">
            <rect x="-68" y="-17" width="136" height="32" rx="16" fill="#FFFFFF" stroke="#14B8A6" stroke-width="3" />
            <text x="0" y="5" text-anchor="middle" font-size="16" font-weight="800" fill="#0C4A6E">🃏 Пам’ять</text>
          </g>
        </g>`;
}
