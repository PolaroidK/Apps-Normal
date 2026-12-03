/**
 * Mengen der WebApp: Portionsgrößen und Mengenbezeichnung.
 *
 * Die Mengenart-Fälle sind dieselben wie in `MengenangabeTest.kt`: App und WebApp
 * müssen für dasselbe Rezept dieselbe Einheit zeigen.
 */
import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { skaliereRezept, skaliereZutat } from '../../../src/portionen.ts';
import { erstelleKorbiUebergabe } from '../../../src/korbi.ts';
import { mengenwort, type Rezept } from '../../../src/rezepte.ts';

const faelle = JSON.parse(readFileSync(new URL('../../../../../app/src/test/resources/mengenarten-faelle.json', import.meta.url), 'utf8')) as
  { mengenarten: { kategorien: string[]; anzahl: number; wort: string; hinweis?: string }[] };

const rezept: Rezept = { id: 42, name: 'Suppe', kategorien: ['Suppen'], portionen: 4, zeit: '20 Min', schwierigkeit: 'Einfach', zutaten: ['½ Bund Petersilie', '2 × 400 g Tomaten'], zutatenGruppiert: [{ gruppe: 'Gemüse', zutaten: ['½ Bund Petersilie', '2 × 400 g Tomaten'] }], zubereitung: ['20 Minuten kochen'], zubereitungZutaten: [['2 × 400 g Tomaten']], tipps: '', imageUrl: 'https://example.com/bild.jpg' };

describe('mengenwort – gemeinsame Fälle mit der App', () => {
  for (const { kategorien, anzahl, wort } of faelle.mengenarten) {
    it(`${anzahl} bei ${kategorien.join(', ')} ergibt ${wort}`, () => assert.equal(mengenwort(kategorien, anzahl), wort));
  }
});

describe('Portionsgrößen', () => {
  for (const [text, erwartet] of [['1,5 kg Mehl', '0,75 kg Mehl'], ['1 1/2 EL Öl', '0,75 EL Öl'], ['½ Bund Petersilie', '0,25 Bund Petersilie'], ['2–4 Tomaten', '1–2 Tomaten'], ['2 × 400 g Tomaten', '1 × 400 g Tomaten'], ['Salz nach Geschmack', 'Salz nach Geschmack'], ['1/0 EL Öl', '1/0 EL Öl']]) {
    it(`${text} ergibt halbiert ${erwartet}`, () => assert.equal(skaliereZutat(text, 4, 2), erwartet));
  }
  it('skaliert Gruppen, Kochzutaten und Korbi mit unverändertem Original', () => {
    const neu = skaliereRezept(rezept, 2);
    assert.deepEqual(neu.zutatenGruppiert[0].zutaten, neu.zutaten);
    assert.deepEqual(neu.zubereitungZutaten[0], ['1 × 400 g Tomaten']);
    assert.deepEqual(neu.zubereitung, rezept.zubereitung);
    assert.equal(erstelleKorbiUebergabe(neu, neu.zutaten).recipe.yieldCount, 2);
    assert.equal(rezept.portionen, 4);
  });
});
