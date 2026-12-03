import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import { erstelleKorbiUebergabe, korbiLink } from '../../../src/korbi.ts';
import type { Rezept } from '../../../src/rezepte.ts';

const rezept: Rezept = {
  id: 42, name: 'Gemüse & Käse', portionen: 4, kategorien: [], zeit: '', schwierigkeit: '',
  zutaten: ['[[GRUPPE]] Gemüse', '½ Bund Petersilie', '1,5 l Milch', '2 Bio Eier', 'Salz nach Geschmack', '', '½ Bund Petersilie'],
  zutatenGruppiert: [], zubereitung: [], zubereitungZutaten: [], tipps: '', imageUrl: '',
};

describe('Korbi-Übergabe', () => {
  it('erhält Originaltexte, Reihenfolge, Duplikate und Rezeptausbeute', () => {
    const daten = erstelleKorbiUebergabe(rezept, rezept.zutaten, 'test-42');
    assert.equal(daten.schema, 'com.yvesproductivity.korbi.ingredients');
    assert.equal(daten.version, 1);
    assert.deepEqual(daten.recipe, { id: '42', name: rezept.name, yieldCount: 4, yieldUnit: 'Portionen' });
    assert.deepEqual(daten.items.map((item) => item.text), ['½ Bund Petersilie', '1,5 l Milch', '2 Bio Eier', 'Salz nach Geschmack', '½ Bund Petersilie']);
    assert.ok(!JSON.stringify(daten).includes('addedBy'));
  });
  it('übergibt genau die ausgewählte Zutat', () => {
    assert.deepEqual(erstelleKorbiUebergabe(rezept, ['2 Bio Eier']).items, [{ text: '2 Bio Eier' }]);
  });
  it('erhält Unicode und URL-Sonderzeichen beim Link-Roundtrip', () => {
    const text = '½ Bund + 20% Käse & Öl\nfrisch';
    const daten = erstelleKorbiUebergabe({ ...rezept, zutaten: [text] }, [text]);
    const link = new URL(korbiLink(daten));
    assert.equal(link.protocol, 'korbi:');
    assert.equal(link.hostname, 'import');
    assert.deepEqual(JSON.parse(link.searchParams.get('payload')!), daten);
  });
  it('stellt pro neuer Aktion eine neue Kennung aus', () => {
    assert.notEqual(erstelleKorbiUebergabe(rezept, rezept.zutaten).requestId, erstelleKorbiUebergabe(rezept, rezept.zutaten).requestId);
  });
  it('verwirft leere und fremde Auswahlen', () => {
    assert.throws(() => erstelleKorbiUebergabe(rezept, ['[[GRUPPE]] Gemüse', '']));
    assert.throws(() => erstelleKorbiUebergabe(rezept, ['Mehl']));
  });
  it('begrenzt Eintragsanzahl und UTF-8-Nutzlast', () => {
    assert.throws(() => erstelleKorbiUebergabe(rezept, Array<string>(201).fill('2 Bio Eier')));
    const text = 'ä'.repeat(33000);
    assert.throws(() => erstelleKorbiUebergabe({ ...rezept, zutaten: [text] }, [text]));
  });
  it('verhindert zu lange App-Links', () => {
    const text = 'ä'.repeat(2000);
    const daten = erstelleKorbiUebergabe({ ...rezept, zutaten: [text] }, [text]);
    assert.throws(() => korbiLink(daten), /einzelne Zutaten/);
    assert.equal(daten.items[0].text, text);
  });
});
