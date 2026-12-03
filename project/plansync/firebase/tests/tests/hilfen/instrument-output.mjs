/**
 * Wertet die Ausgabe von `am instrument -r` aus. Reine Textverarbeitung ohne
 * adb, damit sie ohne Emulator prüfbar ist.
 *
 * Der Runner meldet je Test zwei Statusblöcke (Start mit Code 1, Ende mit
 * Code 0 = bestanden, -2 = Assertion fehlgeschlagen, -1 = Fehler, -3 =
 * ignoriert). Ein fehlgeschlagener Block trägt den Stapel unter `stack=`.
 */
export function failedInstrumentationTests(output) {
  const failures = []
  let current = { cls: '', test: '', stack: [] }
  let inStack = false
  for (const raw of String(output).split(/\r?\n/)) {
    const line = raw.trimEnd()
    if (line.startsWith('INSTRUMENTATION_STATUS: class=')) { current.cls = line.slice('INSTRUMENTATION_STATUS: class='.length); inStack = false }
    else if (line.startsWith('INSTRUMENTATION_STATUS: test=')) { current.test = line.slice('INSTRUMENTATION_STATUS: test='.length); inStack = false }
    else if (line.startsWith('INSTRUMENTATION_STATUS: stack=')) { current.stack = [line.slice('INSTRUMENTATION_STATUS: stack='.length)]; inStack = true }
    else if (line.startsWith('INSTRUMENTATION_STATUS_CODE: ')) {
      inStack = false
      const code = Number(line.slice('INSTRUMENTATION_STATUS_CODE: '.length))
      if (code === -1 || code === -2) failures.push({ name: `${current.cls}.${current.test}`, stack: current.stack.filter(Boolean).slice(0, 6) })
      current.stack = []
    }
    else if (line.startsWith('INSTRUMENTATION_')) inStack = false
    else if (inStack) current.stack.push(line)
  }
  return failures
}

/** Mehrzeilige Zusammenfassung für das CI-Protokoll oder ein leerer Text. */
export function describeInstrumentationFailures(output) {
  return failedInstrumentationTests(output)
    .map((failure) => [`Fehlgeschlagen: ${failure.name}`, ...failure.stack.map((line) => `    ${line}`)].join('\n'))
    .join('\n')
}
