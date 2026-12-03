import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { runInNewContext } from 'node:vm';

const source = readFileSync(new URL('../../../app/src/main/assets/parsers/facebook_public.js', import.meta.url), 'utf8');
const reel = 'https://www.facebook.com/reel/123456789/';
const sd = 'https://video.example.fbcdn.net/sd.mp4?a=1&b=2';
const hd = 'https://video.example.fbcdn.net/hd.mp4?a=1&b=2';
const page = (data, canonical = reel) => `<link rel="canonical" href="${canonical}"><script type="application/json" data-sjs>${JSON.stringify(data)}</script>`;
const legacy = { id: '123456789', browser_native_sd_url: sd, browser_native_hd_url: hd };

function parse(html, { input = reel, status = 200 } = {}) {
  const requests = [];
  const result = runInNewContext(source, {
    URL, atlasJsInput: input,
    fetch2(method, url, options) {
      requests.push({ method, url, options });
      return JSON.stringify({ statusCode: status, url, body: html });
    }
  }, { timeout: 3000 });
  return { data: result ? JSON.parse(result) : null, requests };
}

test('Facebook: geteilten Link über kanonische Video-ID auflösen und HD wählen', () => {
  const { data, requests } = parse(page({ data: { video: { creation_story: {
    short_form_video_context: { playback_video: { videoDeliveryLegacyFields: legacy } }
  } } } }), { input: 'https://www.facebook.com/share/r/ExampleCode/' });
  assert.equal(data.nodes.length, 1);
  assert.equal(data.nodes[0].mediaUrl, hd);
  assert.equal(data.nodes[0].isVideo, true);
  assert.equal(requests.length, 1);
  assert.equal(requests[0].options.headers['User-Agent'], 'facebookexternalhit/1.1');
});

test('Facebook: empfohlenes fremdes Video nicht herunterladen', () => {
  assert.equal(parse(page({ video: { ...legacy, id: '999999999' } })).data, null);
});

test('Facebook: angefragtes Video neben Empfehlungen gezielt auswählen', () => {
  const result = parse(page({ recommendations: [{ id: '999999999', browser_native_hd_url: hd }],
    video: { id: '123456789', browser_native_sd_url: sd } }));
  assert.equal(result.data.nodes[0].mediaUrl, sd);
});

test('Facebook: neue progressive Metadaten mit vererbter Video-ID lesen', () => {
  const result = parse(page({ video: { id: '123456789', videoDeliveryResponseFragment: {
    videoDeliveryResponseResult: { progressive_urls: [
      { progressive_url: sd, metadata: { quality: 'SD' } },
      { progressive_url: hd, metadata: { quality: 'HD' } }
    ] }
  } } }));
  assert.equal(result.data.nodes[0].mediaUrl, hd);
});

test('Facebook: leere HD-Adresse fällt auf SD zurück', () => {
  assert.equal(parse(page({ video: { ...legacy, browser_native_hd_url: null } })).data.nodes[0].mediaUrl, sd);
});

test('Facebook: fremde Downloadhosts und unverschlüsselte URLs ablehnen', () => {
  for (const bad of ['https://fbcdn.net.example.org/video.mp4', 'http://video.example.fbcdn.net/video.mp4',
    'https://user@video.example.fbcdn.net/video.mp4', 'https://video.example.fbcdn.net:8443/video.mp4']) {
    assert.equal(parse(page({ id: '123456789', browser_native_hd_url: bad })).data, null);
  }
});

test('Facebook: DASH/HLS nicht als direkt abspielbare MP4 behandeln', () => {
  assert.equal(parse(page({ ...legacy, browser_native_sd_url: sd.replace('.mp4', '.mpd'),
    browser_native_hd_url: hd.replace('.mp4', '.m3u8') })).data, null);
});

test('Facebook: Anmeldeseite und HTTP-Fehler melden keinen Erfolg', () => {
  assert.equal(parse('<html><form action="/login/">Anmelden</form></html>').data, null);
  assert.equal(parse(page({ video: legacy }), { status: 403 }).data, null);
});

test('Facebook: fremde Skripte werden nicht ausgeführt', () => {
  assert.equal(parse(`<script>throw new Error('Fremdcode');</script>${page({ video: legacy })}`).data.nodes[0].mediaUrl, hd);
});

test('Facebook: Kurzlink ohne Video-ID erhält keinen geratenen Download', () => {
  const { data, requests } = parse(page({ video: legacy }, 'https://www.facebook.com/'),
    { input: 'https://fb.watch/ExampleCode/' });
  assert.equal(data, null);
  assert.equal(requests.length, 1);
});

test('Facebook: fremder kanonischer Host wird nicht aufgerufen', () => {
  const { data, requests } = parse(page({}, 'https://example.org/reel/123456789/'),
    { input: 'https://www.facebook.com/share/r/ExampleCode/' });
  assert.equal(data, null);
  assert.equal(requests.length, 1);
});
