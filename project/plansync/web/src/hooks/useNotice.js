import { useCallback, useEffect, useState } from 'react'

const EMPTY = { text: '', tone: 'info' }

/**
 * Rückmeldung auf Nutzeraktionen. Erfolgsmeldungen verschwinden nach kurzer
 * Zeit; Fehler und Hinweise bleiben, bis eine neue Aktion sie ersetzt.
 */
export default function useNotice() {
  const [notice, setNotice] = useState(EMPTY)
  useEffect(() => {
    if (!notice.text || notice.tone !== 'success') return undefined
    const timer = window.setTimeout(() => setNotice(EMPTY), 3500)
    return () => window.clearTimeout(timer)
  }, [notice])
  const notify = useCallback((text, tone = 'info') => setNotice(text ? { text, tone } : EMPTY), [])
  return [notice, notify]
}
