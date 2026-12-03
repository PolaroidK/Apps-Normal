import { fileURLToPath } from 'node:url'
import { createServer } from 'vite'
import react from '@vitejs/plugin-react'

const web = fileURLToPath(new URL('../', import.meta.url))
const cache = fileURLToPath(new URL('../../../../build/plansync/web-preview-cache/', import.meta.url))
const server = await createServer({
  configFile: false,
  envDir: false,
  cacheDir: cache,
  root: fileURLToPath(new URL('../tests/hilfen/preview/', import.meta.url)),
  plugins: [react()],
  resolve: {
    alias: {
      react: fileURLToPath(new URL('../node_modules/react', import.meta.url)),
      'react-dom': fileURLToPath(new URL('../node_modules/react-dom', import.meta.url)),
      '@fontsource-variable/manrope': fileURLToPath(new URL('../node_modules/@fontsource-variable/manrope', import.meta.url)),
    },
  },
  server: { host: '127.0.0.1', port: 5180, strictPort: true, hmr: false, fs: { allow: [web, cache] } },
})
await server.listen()
console.log('Synthetische Dienstplan-Vorschau ohne Firebase: http://127.0.0.1:5180')
