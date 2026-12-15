/**
 * Синхронні inline SVG-іконки верхнього HUD (Рівень 3):
 * гарантують миттєвий 0-кадровий рендер кнопки «Додому» без асинхронного
 * roundtrip через Service Worker та миготіння порожнім білим колом.
 * Геометрія 1:1 відповідає `shared-assets/svg/ic_home.svg`.
 */

export const HOME_ICON_SVG =
  '<svg class="btn-home-icon" viewBox="0 0 100 100" width="30" height="30" aria-hidden="true" focusable="false">' +
  '<path d="M50,14 L12,48 H24 V84 H43 V60 H57 V84 H76 V48 H88 Z" fill="#2563EB" />' +
  '<path d="M50,38 m-8,0 a8,8 0 1,0 16,0 a8,8 0 1,0 -16,0" fill="#FBBF24" />' +
  '</svg>';
