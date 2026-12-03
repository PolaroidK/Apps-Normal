import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import { zeitAusSchritt } from '../../../src/kochzeit.ts';

describe('zeitAusSchritt – Timer des Kochmodus', () => {
  for (const [text, sekunden] of [
    ['Bei 180 Grad 30 Minuten backen.', 30 * 60],
    ['30 min ruhen lassen', 30 * 60],
    ['2 Stunden kühlen', 2 * 3600],
    ['1 Std. gehen lassen', 3600],
    ['Zwiebeln fein hacken.', 0],
    ['Bei 200 Grad vorheizen.', 0],
  ] as const) {
    it(`„${text}“ ergibt ${sekunden} Sekunden`, () => assert.equal(zeitAusSchritt(text), sekunden));
  }
});
