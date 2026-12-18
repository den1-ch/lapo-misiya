import { defineConfig } from 'vitest/config';

export default defineConfig({
  define: {
    __DEV_QA__: JSON.stringify(false),
  },
  test: {
    environment: 'happy-dom',
    setupFiles: ['./tests/setup.ts'],
    include: ['tests/**/*.test.ts'],
    clearMocks: true,
    restoreMocks: true,
    coverage: {
      provider: 'v8',
      reporter: ['text', 'json-summary', 'html'],
      reportsDirectory: './coverage',
      include: [
        'src/data/**/*.ts',
        'src/engine/**/*.ts',
        'src/audio/**/*.ts',
        'src/ports/**/*.ts',
        'src/views/ChildProfileSection.ts',
        'src/views/FamilyPhotosSection.ts',
        'src/views/WelcomeSplashOverlay.ts',
        'src/screens/ParentDashboardModal.ts',
        'src/screens/ScreenRouter.ts',
        'public/sw.js',
      ],
      thresholds: {
        // KPI з docs/qa/testing-and-coverage.md (4-рівнева архітектура):
        'src/data/**': { lines: 92, branches: 82 },
        'src/engine/**': { lines: 90, branches: 80 },
        'src/audio/**': { lines: 90, branches: 80 },
        'src/ports/**': { lines: 90, branches: 80 },
        'src/views/ChildProfileSection.ts': { lines: 80 },
        'src/views/FamilyPhotosSection.ts': { lines: 80 },
        'src/views/WelcomeSplashOverlay.ts': { lines: 80 },
        'src/screens/ParentDashboardModal.ts': { lines: 85 },
        'src/screens/ScreenRouter.ts': { lines: 90 },
        'public/sw.js': { lines: 85, branches: 80 },
      },
    },
  },
});
