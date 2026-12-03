import { useEffect } from 'react'

/** Warnt vor dem Verlassen der Seite, solange eine Änderung noch nicht bestätigt ist. */
export default function useUnloadGuard(active) {
  useEffect(() => {
    if (!active) return undefined
    const warn = (event) => {
      event.preventDefault()
      event.returnValue = ''
    }
    window.addEventListener('beforeunload', warn)
    return () => window.removeEventListener('beforeunload', warn)
  }, [active])
}
