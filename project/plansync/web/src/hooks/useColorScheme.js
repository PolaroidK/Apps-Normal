import { useEffect, useSyncExternalStore } from 'react'

const QUERY = '(prefers-color-scheme: dark)'
const subscribe = (listener) => {
  const media = window.matchMedia(QUERY)
  media.addEventListener('change', listener)
  return () => media.removeEventListener('change', listener)
}
const systemPrefersDark = () => window.matchMedia(QUERY).matches

/**
 * Setzt Hell- oder Dunkeldarstellung am Dokument. `preference` entspricht dem
 * Profilfeld `isDarkMode` der Android-App: true, false oder null für System.
 */
export default function useColorScheme(preference = null) {
  const systemDark = useSyncExternalStore(subscribe, systemPrefersDark, () => false)
  const dark = preference ?? systemDark
  useEffect(() => {
    const root = document.documentElement
    root.dataset.colorScheme = dark ? 'dark' : 'light'
    document.querySelector('meta[name="theme-color"]')?.setAttribute('content', dark ? '#1c1b1a' : '#e7e5e2')
  }, [dark])
  return dark
}
