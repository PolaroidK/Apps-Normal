import type { Rezept } from './rezepte.ts';

const brueche: Record<string, number> = { '¼': .25, '½': .5, '¾': .75, '⅐': 1/7, '⅑': 1/9, '⅒': .1, '⅓': 1/3, '⅔': 2/3, '⅕': .2, '⅖': .4, '⅗': .6, '⅘': .8, '⅙': 1/6, '⅚': 5/6, '⅛': .125, '⅜': .375, '⅝': .625, '⅞': .875 };
const zahl = `(?:\\d+\\s+\\d+\\s*/\\s*\\d+|\\d+\\s*/\\s*\\d+|\\d*\\s*[${Object.keys(brueche).join('')}]|\\d+(?:[.,]\\d+)?)`;
const menge = new RegExp(`^(\\s*(?:(?:ca\\.?|circa|etwa)\\s+)?)(${zahl})(?:\\s*([–—-]|bis)\\s*(${zahl}))?(.*)$`, 'i');
function wert(text: string): number {
  const roh = text.trim();
  const bruch = brueche[roh.slice(-1)];
  if (bruch !== undefined) return Number(roh.slice(0, -1).trim() || 0) + bruch;
  if (roh.includes('/')) {
    const [links, rechts] = roh.split('/').map(s => s.trim());
    const teile = links.split(/\s+/).map(Number);
    return Number(rechts) > 0 ? (teile.length === 2 ? teile[0] : 0) + teile.at(-1)! / Number(rechts) : NaN;
  }
  return Number(roh.replace(',', '.'));
}
export function skaliereZutat(text: string, basis: number, ziel: number): string {
  if (!(basis > 0 && ziel > 0)) throw new Error('Die Portionszahl muss positiv sein.');
  if (basis === ziel || text.trimStart().startsWith('[[GRUPPE]]')) return text;
  const m = menge.exec(text);
  if (!m || /^[/,.]/.test(m[5])) return text;
  const erste = wert(m[2]), zweite = m[4] ? wert(m[4]) : undefined;
  if (!Number.isFinite(erste) || (zweite !== undefined && !Number.isFinite(zweite))) return text;
  const format = (n: number) => String(Math.round((n * ziel / basis + Number.EPSILON) * 1000) / 1000).replace('.', ',');
  return m[1] + format(erste) + (zweite === undefined ? '' : `–${format(zweite)}`) + m[5];
}
export function skaliereRezept(rezept: Rezept, portionen: number): Rezept {
  const skalieren = (z: string) => skaliereZutat(z, Math.max(1, rezept.portionen), portionen);
  return { ...rezept, portionen, zutaten: rezept.zutaten.map(skalieren),
    zutatenGruppiert: rezept.zutatenGruppiert.map(g => ({ ...g, zutaten: g.zutaten.map(skalieren) })),
    zubereitungZutaten: rezept.zubereitungZutaten.map(s => s.map(skalieren)) };
}
