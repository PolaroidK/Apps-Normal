/**
 * Zugang des Import-Workers: Pfade, Methoden, CORS, Anmeldung und Importrecht
 * werden geprüft, bevor ein kostenpflichtiger Erkennungsaufruf hinausgeht.
 *
 * Beide Gegenstellen laufen über fetch und werden hier lokal ersetzt: Googles
 * Schlüsselendpunkt liefert einen lokal erzeugten Schlüssel, die Erkennungs-API
 * lehnt jeden Aufruf ab und zählt ihn nur.
 */
import { before, beforeEach, describe, it, mock } from 'node:test';
import assert from 'node:assert/strict';
import { exportJWK, generateKeyPair, SignJWT } from 'jose';
import worker, { type Env } from '../../../src/index.ts';

const env: Env = {
  FIREBASE_PROJEKT_ID: 'synthetischer-test', ERLAUBTE_UIDS: 'test-admin',
  ANTHROPIC_API_KEY: 'nur-test-kein-schluessel', ERLAUBTE_HERKUNFT: 'https://test.example',
};
let signKey: Awaited<ReturnType<typeof generateKeyPair>>['privateKey'];
let erkennung: Request[] = [];

before(async () => {
  const pair = await generateKeyPair('RS256');
  signKey = pair.privateKey;
  const jwk = { ...await exportJWK(pair.publicKey), kid: 'lokaler-test', alg: 'RS256', use: 'sig' };
  mock.method(globalThis, 'fetch', async (input: RequestInfo | URL, init?: RequestInit) => {
    const anfrage = new Request(input, init);
    const adresse = new URL(anfrage.url);
    if (adresse.hostname === 'www.googleapis.com') return Response.json({ keys: [jwk] });
    if (adresse.hostname === 'api.anthropic.com') {
      erkennung.push(anfrage);
      return Response.json({ type: 'error', error: { type: 'invalid_request_error', message: 'Testattrappe' } }, { status: 400 });
    }
    throw new Error(`Unerwarteter Netzaufruf: ${anfrage.url}`);
  });
});

beforeEach(() => { erkennung = []; });

async function token(uid = 'test-admin', issuer = 'synthetischer-test', audience = 'synthetischer-test') {
  return new SignJWT({}).setProtectedHeader({ alg: 'RS256', kid: 'lokaler-test' })
    .setSubject(uid).setIssuer(`https://securetoken.google.com/${issuer}`)
    .setAudience(audience).setIssuedAt().setExpirationTime('1h').sign(signKey);
}

async function request(path = '/import', method = 'POST', bearer?: string, body = '{"typ":"text","inhalt":"Testbrot"}') {
  const headers = { Origin: 'https://test.example', ...(bearer ? { Authorization: `Bearer ${bearer}` } : {}) };
  return worker.fetch(new Request(`https://worker.example${path}`, { method, headers, ...(method === 'POST' ? { body } : {}) }), env);
}

describe('Worker-Zugang ohne externe Dienste', () => {
  it('liefert 404 für unbekannte Pfade und 405 für falsche Methoden', async () => {
    assert.equal((await request('/unbekannt')).status, 404);
    assert.equal((await request('/import', 'GET')).status, 405);
    assert.equal(erkennung.length, 0);
  });
  it('bestätigt nur erlaubte CORS-Herkünfte', async () => {
    const response = await request('/import', 'OPTIONS');
    assert.equal(response.status, 204);
    assert.equal(response.headers.get('Access-Control-Allow-Origin'), 'https://test.example');
    const foreign = await worker.fetch(new Request('https://worker.example/import', {
      method: 'OPTIONS', headers: { Origin: 'https://fremd.example' },
    }), env);
    assert.equal(foreign.headers.has('Access-Control-Allow-Origin'), false);
  });
  it('verweigert fehlende, ungültige, fremde und unbefristete Tokens vor einem kostenpflichtigen Aufruf', async () => {
    const missingExpiry = await new SignJWT({}).setProtectedHeader({ alg: 'RS256', kid: 'lokaler-test' })
      .setSubject('test-admin').setIssuer('https://securetoken.google.com/synthetischer-test')
      .setAudience('synthetischer-test').setIssuedAt().sign(signKey);
    for (const bearer of [undefined, 'ungueltig', await token('test-admin', 'fremdes-projekt'),
      await token('test-admin', undefined, 'fremdes-projekt'), missingExpiry]) {
      assert.equal((await request('/import', 'POST', bearer)).status, 401);
    }
    assert.equal(erkennung.length, 0);
  });
  it('liefert 403 ohne Importrecht und liest erst danach die Rezeptvorlage', async () => {
    assert.equal((await request('/import', 'POST', await token('fremdes-konto'))).status, 403);
    assert.equal((await request('/import', 'POST', await token(), 'kein-json')).status, 400);
    assert.equal(erkennung.length, 0);
  });
  it('ruft die Erkennung für einen berechtigten Aufruf genau einmal mit dem Schlüssel des Workers auf', async () => {
    await request('/import', 'POST', await token());
    assert.equal(erkennung.length, 1);
    assert.equal(erkennung[0].headers.get('x-api-key'), 'nur-test-kein-schluessel');
    assert.match(await erkennung[0].text(), /Testbrot/);
  });
});
