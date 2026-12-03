import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import { flacheZutaten, pruefeRezept, type ErkanntesRezept } from '../../../../shared/rezept-schema.ts';

/** Ein gültiges Rezept als Ausgangspunkt; die Tests verändern jeweils ein Feld. */
function gueltigesRezept(): ErkanntesRezept {
  return {
    name: 'Käsekuchen',
    kategorien: ['Gebäck'],
    portionen: 12,
    zeit: '1 Std. 30 Min.',
    schwierigkeit: 'Mittel',
    zutatenGruppiert: [{ gruppe: 'Für den Teig', zutaten: ['250 g Mehl', '125 g Butter'] }],
    zubereitung: ['Mehl und Butter verkneten.', 'Bei 180 Grad 30 Minuten backen.'],
    zubereitungZutaten: [{ zutaten: ['250 g Mehl', '125 g Butter'] }, { zutaten: [] }],
    tipps: '',
  };
}

describe('pruefeRezept', () => {
  it('lässt ein vollständiges Rezept durch', () => {
    const ergebnis = pruefeRezept(gueltigesRezept());
    assert.deepEqual(ergebnis.fehler, []);
    assert.equal(ergebnis.gueltig, true);
  });

  it('beanstandet eine abweichende Länge der Schritt-Zuordnung', () => {
    // Der wichtigste Fall: das Schema kann diese Regel nicht ausdrücken, und bei
    // Verschiebung hebt der Kochmodus die Zutaten des falschen Schritts hervor.
    const rezept = gueltigesRezept();
    rezept.zubereitungZutaten = [{ zutaten: [] }];
    const ergebnis = pruefeRezept(rezept);
    assert.equal(ergebnis.gueltig, false);
    assert.match(ergebnis.fehler.join(' '), /zubereitungZutaten/);
  });

  const kaputt: [string, (r: ErkanntesRezept) => void][] = [
    ['name', (r) => { r.name = '  '; }],
    ['kategorien', (r) => { r.kategorien = []; }],
    ['zubereitung', (r) => { r.zubereitung = []; r.zubereitungZutaten = []; }],
    ['zutaten', (r) => { r.zutatenGruppiert = []; }],
  ];
  for (const [feld, kaputtmachen] of kaputt) {
    it(`beanstandet fehlendes Feld: ${feld}`, () => {
      const rezept = gueltigesRezept();
      kaputtmachen(rezept);
      assert.equal(pruefeRezept(rezept).gueltig, false);
    });
  }

  it('warnt bei Schritt-Zutaten, die nicht wörtlich in der Liste stehen', () => {
    const rezept = gueltigesRezept();
    rezept.zubereitungZutaten = [{ zutaten: ['Mehl'] }, { zutaten: [] }];
    const ergebnis = pruefeRezept(rezept);
    // Kein Fehler: die App vergleicht per Text und verträgt Abweichungen.
    assert.equal(ergebnis.gueltig, true);
    assert.equal(ergebnis.warnungen.length, 1);
  });

  it('lehnt den internen Gruppenmarker in Zutaten ab', () => {
    const rezept = gueltigesRezept();
    rezept.zutatenGruppiert = [{ gruppe: '', zutaten: ['[[GRUPPE]] Für den Teig'] }];
    assert.equal(pruefeRezept(rezept).gueltig, false);
  });

  it('zieht die Gruppen zu einer flachen Liste zusammen', () => {
    assert.deepEqual(
      flacheZutaten([
        { gruppe: 'Teig', zutaten: ['250 g Mehl'] },
        { gruppe: 'Belag', zutaten: ['500 g Quark', '2 Eier'] },
      ]),
      ['250 g Mehl', '500 g Quark', '2 Eier'],
    );
  });
});
