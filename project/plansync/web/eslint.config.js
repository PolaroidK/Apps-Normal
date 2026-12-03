import js from '@eslint/js'
import globals from 'globals'
import reactHooks from 'eslint-plugin-react-hooks'
import reactRefresh from 'eslint-plugin-react-refresh'
import { defineConfig, globalIgnores } from 'eslint/config'

export default defineConfig([
  globalIgnores(['dist']),
  {
    files: ['**/*.{js,jsx}'],
    extends: [
      js.configs.recommended,
      reactHooks.configs.flat.recommended,
      reactRefresh.configs.vite,
    ],
    languageOptions: {
      globals: globals.browser,
      parserOptions: { ecmaFeatures: { jsx: true } },
    },
  },
  {
    // Die Vite-Konfiguration läuft in Node und nicht im Browser: `process` und
    // `__dirname` sind dort definiert. Ohne diese Anmeldung meldet `no-undef`
    // sie als unbekannt.
    files: ['vite.config.js'],
    languageOptions: { globals: globals.node },
  },
])
