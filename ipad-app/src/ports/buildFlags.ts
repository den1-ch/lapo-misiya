/**
 * Прапорці етапу збірки (compile-time build flags) для «Лапо-Місія».
 * У продакшн-збірках (`npm run build` / `build_ipad_pwa.py`) `__DEV_QA__` замінюється на `false`,
 * що дозволяє Rollup/esbuild повністю видалити `QaBridge` через dead-code elimination.
 */

export const DEV_QA: boolean = __DEV_QA__;

export interface DevQaHooks {
  recordBreadcrumb(kind: string, detail: string): void;
  isQaModeEnabled(): boolean;
  setQaModeEnabled(enabled: boolean): void;
}
