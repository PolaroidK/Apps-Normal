const assert = require('node:assert/strict')
const { describe, it } = require('node:test')
const pairing = require('../../../pairing')

describe('Kopplungscode', () => {
  it('besteht aus genau sechs Ziffern', () => {
    for (let run = 0; run < 500; run += 1) {
      assert.match(pairing.makeWearCode(), /^\d{6}$/)
    }
  })

  it('erlaubt führende Nullen und nutzt damit den vollen Coderaum', () => {
    const codes = new Set()
    for (let run = 0; run < 5000; run += 1) {
      codes.add(pairing.makeWearCode())
    }
    assert.ok(codes.size > 4000, `zu wenige verschiedene Codes: ${codes.size}`)
  })

  it('akzeptiert nur sechsstellige Ziffernfolgen', () => {
    assert.equal(pairing.isWearCode('000042'), true)
    assert.equal(pairing.isWearCode('12345'), false)
    assert.equal(pairing.isWearCode('1234567'), false)
    assert.equal(pairing.isWearCode('12a456'), false)
    assert.equal(pairing.isWearCode(''), false)
  })
})

describe('Dokument-IDs', () => {
  it('sind stabil, aber verraten den Code nicht', () => {
    const id = pairing.wearCodeDocId('123456')
    assert.equal(id, pairing.wearCodeDocId('123456'))
    assert.notEqual(id, pairing.wearCodeDocId('123457'))
    assert.equal(id.includes('123456'), false)
    assert.match(id, /^[0-9a-f]{64}$/)
  })

  it('trennen Aufrufer voneinander und speichern die Adresse nicht', () => {
    const id = pairing.callerDocId('203.0.113.7')
    assert.equal(id, pairing.callerDocId('203.0.113.7'))
    assert.notEqual(id, pairing.callerDocId('203.0.113.8'))
    assert.equal(id.includes('203.0.113'), false)
  })

  it('behandeln unbekannte Aufrufer als eine Gruppe', () => {
    assert.equal(pairing.callerDocId(''), pairing.callerDocId(undefined))
  })
})

describe('Versuchsbegrenzung', () => {
  const now = 1_800_000_000_000

  it('lässt den ersten Versuch durch und startet das Zeitfenster', () => {
    const result = pairing.evaluateAttempts({ failures: 0, windowStartedAtMillis: 0, now })
    assert.equal(result.throttled, false)
    assert.equal(result.failures, 0)
    assert.equal(result.windowStartedAtMillis, now)
  })

  it('sperrt nach der erlaubten Anzahl Fehlversuche', () => {
    const result = pairing.evaluateAttempts({
      failures: pairing.REDEEM_MAX_FAILURES,
      windowStartedAtMillis: now - 60_000,
      now,
    })
    assert.equal(result.throttled, true)
    assert.ok(result.retryAfterSeconds > 0)
    assert.ok(result.retryAfterSeconds <= pairing.REDEEM_WINDOW_MS / 1000)
  })

  it('lässt einen Versuch unterhalb der Grenze noch zu', () => {
    const result = pairing.evaluateAttempts({
      failures: pairing.REDEEM_MAX_FAILURES - 1,
      windowStartedAtMillis: now - 60_000,
      now,
    })
    assert.equal(result.throttled, false)
    assert.equal(result.failures, pairing.REDEEM_MAX_FAILURES - 1)
    assert.equal(result.windowStartedAtMillis, now - 60_000)
  })

  it('vergisst Fehlversuche nach Ablauf des Zeitfensters', () => {
    const result = pairing.evaluateAttempts({
      failures: 99,
      windowStartedAtMillis: now - pairing.REDEEM_WINDOW_MS - 1,
      now,
    })
    assert.equal(result.throttled, false)
    assert.equal(result.failures, 0)
    assert.equal(result.windowStartedAtMillis, now)
  })

  it('verkraftet fehlende oder unsinnige Zählerstände', () => {
    const result = pairing.evaluateAttempts({ failures: undefined, windowStartedAtMillis: undefined, now })
    assert.equal(result.throttled, false)
    assert.equal(result.failures, 0)
  })
})

describe('Gültigkeit', () => {
  const now = 1_800_000_000_000

  it('erkennt abgelaufene und fehlende Ablaufzeiten', () => {
    assert.equal(pairing.isExpired(now - 1, now), true)
    assert.equal(pairing.isExpired(0, now), true)
    assert.equal(pairing.isExpired(undefined, now), true)
    assert.equal(pairing.isExpired(now + pairing.WEAR_PAIRING_TTL_MS, now), false)
  })
})
