import { useEffect, useState } from 'react'

/** Aktuelle Zeit in Sekunden, einmal pro Minute aktualisiert. */
export default function useMinuteClock() {
  const [nowEpoch, setNowEpoch] = useState(() => Math.floor(Date.now() / 1000))
  useEffect(() => {
    const timer = window.setInterval(() => setNowEpoch(Math.floor(Date.now() / 1000)), 60_000)
    return () => window.clearInterval(timer)
  }, [])
  return nowEpoch
}
