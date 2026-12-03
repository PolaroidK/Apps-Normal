import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { runInNewContext } from 'node:vm';

const source = name => readFileSync(new URL(`../../../app/src/main/assets/parsers/${name}`, import.meta.url), 'utf8');

function saveinsta(html, { missingToken = false, response = null } = {}) {
  const requests = [];
  const result = runInNewContext(source('saveinsta_to_downloader.js'), {
    inAndroid: true, atlasJsInput: 'https://www.instagram.com/reel/ABC123/', logD() {}, logE() {},
    fetch2(method, url, options) {
      requests.push({ method, url, body: options.body });
      let body;
      if (method === 'GET') body = missingToken ? '<html></html>' : "var k_exp = '123'; var k_token = 'fixture'; var k_lang = 'de';";
      else if (url.endsWith('/userverify')) body = JSON.stringify({ token: 'fixture-verify' });
      else body = response ?? JSON.stringify({ status: 'ok', v: 'v1', data: html });
      return JSON.stringify({ url, statusCode: 200, headers: {}, body });
    }
  }, { timeout: 3000 });
  return { data: result ? JSON.parse(result) : null, requests };
}

test('saveinsta: Video und Foto werden unterschieden, doppelte Links entfernt', () => {
  const videoHtml = '<div class="download-items"><img src="https://example.cdninstagram.com/thumb.jpg"><a href="https://example.cdninstagram.com/video.mp4?a=1&amp;b=2" title="Download Video">Video</a></div>';
  const photoHtml = '<div class="download-items"><a href="https://example.cdninstagram.com/photo.jpg" title="Download Photo">Foto</a><select><option value="https://example.cdninstagram.com/large.jpg">Original</option></select></div>';
  const { data, requests } = saveinsta(videoHtml + videoHtml + photoHtml);
  assert.equal(data.nodes.length, 2);
  assert.equal(data.nodes[0].isVideo, true);
  assert.equal(data.nodes[0].mediaUrl, 'https://example.cdninstagram.com/video.mp4?a=1&b=2');
  assert.equal(data.nodes[1].isVideo, false);
  assert.equal(data.nodes[1].mediaUrl, 'https://example.cdninstagram.com/large.jpg');
  assert.equal(requests.length, 3);
  assert.equal(new URLSearchParams(requests[2].body).get('cftoken'), 'fixture-verify');
});
test('saveinsta: fehlende Seitentoken brechen vor der Anfrage ab', () => {
  const { data, requests } = saveinsta('', { missingToken: true });
  assert.equal(data, null); assert.equal(requests.length, 1);
});
test('saveinsta: Fehlerantwort ergibt keinen erfolgreichen Download', () => {
  assert.equal(saveinsta('', { response: JSON.stringify({ status: 'error', mess: 'unavailable' }) }).data, null);
  assert.equal(saveinsta('', { response: '<html>unavailable</html>' }).data, null);
});
const photo = { id: 'example-photo', media_type: 1, image_versions2: { candidates: [
  { width: 320, height: 320, url: 'https://example.cdninstagram.com/small.jpg' },
  { width: 1080, height: 1080, url: 'https://example.cdninstagram.com/photo.jpg' }
] } };
const video = { id: 'example-video', media_type: 2, video_versions: [
  { width: 360, height: 640, url: 'https://example.cdninstagram.com/small.mp4' },
  { width: 1080, height: 1920, url: 'https://example.cdninstagram.com/video.mp4' }
] };

function parse(name, payload, { pageOnly = false, link = 'https://www.instagram.com/p/ABC123/' } = {}) {
  let calls = 0;
  const result = runInNewContext(source(name), {
    inAndroid: true, atlasJsInput: link, logD() {}, logE() {},
    fetch2(method, url) {
      calls++;
      let body = '{}';
      if (url.includes('graphql') && !pageOnly) body = JSON.stringify(payload);
      else if (url.includes('/p/')) body = `<script type="application/json" data-sjs>${JSON.stringify(payload)}</script>`;
      return JSON.stringify({ url, statusCode: 200, headers: { 'set-cookie': 'csrftoken=fixture; Path=/' }, body });
    }
  }, { timeout: 3000 });
  return { data: result ? JSON.parse(result) : null, calls };
}

for (const name of ['instagram_nologin5_polaris.js', 'instagram_shortcode_graphql.js']) {
  const polaris = name.includes('nologin');
  const wrap = media => polaris
    ? { data: { xig_polaris_media: { if_not_gated_logged_out: media } } }
    : { data: { xdt_shortcode_media: media } };
  test(`${name}: höchste Fotoauflösung`, () => {
    const { data } = parse(name, wrap(photo));
    assert.equal(data.nodes[0].mediaUrl, 'https://example.cdninstagram.com/photo.jpg');
    assert.equal(data.nodes[0].isVideo, false);
  });
  test(`${name}: höchste Videoauflösung`, () => {
    const { data } = parse(name, wrap(video));
    assert.equal(data.nodes[0].mediaUrl, 'https://example.cdninstagram.com/video.mp4');
    assert.equal(data.nodes[0].isVideo, true);
  });
  test(`${name}: gemischtes Karussell`, () => {
    const { data } = parse(name, wrap({ carousel_media: [photo, video] }));
    assert.equal(data.nodes.length, 2);
  });
  test(`${name}: leere Antwort meldet keinen Erfolg`, () => assert.equal(parse(name, {}).data, null));
  test(`${name}: Webseiten-Fallback`, () => {
    const payload = { data: { xig_polaris_media: { if_not_gated_logged_out: photo } } };
    assert.equal(parse(name, payload, { pageOnly: true }).data.nodes[0].mediaUrl, 'https://example.cdninstagram.com/photo.jpg');
  });
  test(`${name}: private Stories werden nicht scheinbar heruntergeladen`, () => {
    const { data, calls } = parse(name, wrap(photo), { link: 'https://www.instagram.com/stories/example/123/' });
    assert.equal(data, null);
    assert.equal(calls, 0);
  });
}
