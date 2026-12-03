// Abnahme (Stufe 4): Admin-SDK- und Windows-Katalog-Läufe der Functions gegen die lokalen Emulatoren. Sie liegen
// in firebase/functions/tests/abnahme/ und laufen in derselben Node-Laufzeit wie die Functions (Node.js 24).
import { test } from 'node:test';
import { fileURLToPath } from 'node:url';
import { setzeEmulatorUmgebung, starte } from '../hilfen/emulator-umgebung.mjs';

const functions = fileURLToPath(new URL('../../../functions/', import.meta.url));

test('Functions bestehen ihre Abnahme gegen die lokalen Emulatoren', async () => {
  setzeEmulatorUmgebung();
  await starte(process.execPath, ['../../../tools/test-runner.mjs', 'solvex', '--stufe', 'abnahme'], functions);
});
