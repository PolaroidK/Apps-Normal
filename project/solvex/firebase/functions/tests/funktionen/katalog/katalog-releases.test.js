const { test } = require('node:test');
const assert = require('node:assert/strict');
const { releaseFileKey } = require('../../../catalogReleases');
test('Versionswechsel behalten die Dateifamilie, Produkt und Variante bleiben getrennt', () => {
  for (const [a, b] of [['Solvex_1.0.apk', 'Solvex_1.1.apk'], ['Solvex_2.5_APP.apk', 'Solvex_2.6_APP.apk'], ['Solvex_2.5_WATCH.apk', 'Solvex_2.6_WATCH.apk'], ['Oryven-Setup-1.0.49.exe', 'Oryven-Setup-1.0.50.exe'], ['Tools-v1.2.3.zip', 'Tools-v1.3.0.zip']]) assert.equal(releaseFileKey(a), releaseFileKey(b));
  assert.notEqual(releaseFileKey('Solvex_1.0_APP.apk'), releaseFileKey('Solvex_1.0_WATCH.apk'));
  assert.notEqual(releaseFileKey('Solvex_1.0.apk'), releaseFileKey('Anderes_1.0.apk'));
  assert.notEqual(releaseFileKey('Werkzeug_1.0.zip'), releaseFileKey('Werkzeug_1.0.exe'));
});
