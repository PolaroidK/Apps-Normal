/*
 * saveinsta.to Instagram parser for QuickJS.
 *
 * Mirrors https://saveinsta.to/en1 (app-v2.min.js ksearchvideo):
 *   1. GET home page, read k_exp / k_token / k_url_search / k_lang.
 *   2. POST /api/userverify {url} -> {token}; the page uses it as cftoken
 *      when no Turnstile token is available.
 *   3. POST k_url_search {k_exp,k_token,q,t:"media",lang,v:"v2",cftoken,html:""}
 *      -> {status:"ok", v:"v1", data:"<ul class=download-box>...</ul>"}
 *   Download links are proxy links on dl.snapcdn.app.
 */
;
function runSaveinstaToDownloaderParse() {
  'use strict';

  var NAME = 'saveinsta.to';
  var ORIGIN = 'https://saveinsta.to';
  var HOME_URL = ORIGIN + '/en1';
  var VERIFY_URL = ORIGIN + '/api/userverify';
  var DEFAULT_SEARCH_URL = ORIGIN + '/api/ajaxSearch';
  var USER_AGENT =
    'Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/142.0.0.0 Safari/537.36';

  function logError() {
    if (typeof logE !== 'undefined') logE.apply(null, arguments);
  }

  function logDebug() {
    if (typeof logD !== 'undefined') logD.apply(null, arguments);
  }

  function getUrl() {
    if (typeof inAndroid !== 'undefined' && typeof atlasJsInput !== 'undefined') return atlasJsInput;
    return '_atlasv_url_';
  }

  function clip(text, max) {
    var value = String(text == null ? '' : text);
    var limit = max > 0 ? max : 180;
    return value.length > limit ? value.slice(0, limit) : value;
  }

  function trim(text) {
    return String(text == null ? '' : text).replace(/^\s+|\s+$/g, '');
  }

  function isHttpUrl(text) {
    return /^https?:\/\//i.test(String(text || ''));
  }

  function decodeHtml(text) {
    return String(text == null ? '' : text)
      .replace(/&amp;/g, '&')
      .replace(/&quot;/g, '"')
      .replace(/&#39;/g, "'")
      .replace(/&#x2F;/gi, '/')
      .replace(/&lt;/g, '<')
      .replace(/&gt;/g, '>');
  }

  function formEncode(params) {
    var parts = [];
    for (var key in params) {
      if (!Object.prototype.hasOwnProperty.call(params, key)) continue;
      parts.push(encodeURIComponent(key) + '=' + encodeURIComponent(params[key] == null ? '' : String(params[key])));
    }
    return parts.join('&');
  }

  function parseHeaders(headers) {
    if (!headers) return {};
    if (typeof headers === 'object') return headers;
    try {
      return JSON.parse(String(headers)) || {};
    } catch (e) {
      return {};
    }
  }

  function wrapResponse(url, payload) {
    if (payload && typeof payload === 'object' && (payload['statusCode'] != null || payload['body'] != null)) {
      return {
        url: payload['url'] || url,
        statusCode: payload['statusCode'],
        headers: parseHeaders(payload['headers']),
        body: payload['body'],
      };
    }
    return { url: url, statusCode: 0, headers: {}, body: payload };
  }

  function sendRequest(method, url, body, headers) {
    var options = { method: method, headers: headers, followRedirects: true };
    if (body != null) options['body'] = body;
    try {
      if (typeof fetch2 === 'undefined') {
        logError(NAME + ' fetch2 missing');
        return null;
      }
      var raw = fetch2(method, url, options);
      if (raw == null) {
        logError(NAME + ' fetch2 returned null:', method, url);
        return null;
      }
      return wrapResponse(url, typeof raw === 'string' ? JSON.parse(raw) : raw);
    } catch (e) {
      logError(NAME + ' request failed:', method, url, e && e.message);
      return null;
    }
  }

  function ajaxHeaders() {
    return {
      accept: '*/*',
      'accept-language': 'en-US,en;q=0.9',
      'content-type': 'application/x-www-form-urlencoded; charset=UTF-8',
      origin: ORIGIN,
      referer: HOME_URL,
      'user-agent': USER_AGENT,
      'x-requested-with': 'XMLHttpRequest',
    };
  }

  function pageVar(html, name) {
    var text = String(html || '');
    var key = String(name || '');
    if (!key) return '';
    var from = 0;
    while (from < text.length) {
      var at = text.indexOf(key, from);
      if (at < 0) return '';
      var before = at > 0 ? text.charAt(at - 1) : '';
      var after = text.charAt(at + key.length);
      if (!isWordChar(before) && !isWordChar(after)) {
        var value = readQuotedAssignment(text, at + key.length);
        if (value != null) return value;
      }
      from = at + key.length;
    }
    return '';
  }

  function isWordChar(ch) {
    var code = String(ch || '').charCodeAt(0);
    return (code >= 48 && code <= 57) || (code >= 65 && code <= 90) || (code >= 97 && code <= 122) || code === 95;
  }

  function isPageSpace(ch) {
    var code = String(ch || '').charCodeAt(0);
    return code === 32 || code === 9 || code === 10 || code === 12 || code === 13;
  }

  function readQuotedAssignment(text, index) {
    var i = index;
    while (isPageSpace(text.charAt(i))) i++;
    if (text.charAt(i) !== '=') return null;
    i++;
    while (isPageSpace(text.charAt(i))) i++;
    var quote = text.charAt(i);
    if (quote !== '"' && quote !== "'") return null;
    var end = text.indexOf(quote, i + 1);
    if (end < 0) return null;
    return text.slice(i + 1, end);
  }

  function loadPageConfig() {
    var response = sendRequest('GET', HOME_URL, null, {
      accept: 'text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8',
      'accept-language': 'en-US,en;q=0.9',
      'user-agent': USER_AGENT,
    });
    if (!response || !response['body']) {
      logError(NAME + ' home empty:', 'status=' + (response && response['statusCode']));
      return null;
    }
    var html = String(response['body']);
    var config = {
      exp: pageVar(html, 'k_exp'),
      token: pageVar(html, 'k_token'),
      searchUrl: pageVar(html, 'k_url_search') || DEFAULT_SEARCH_URL,
      lang: pageVar(html, 'k_lang') || 'en',
    };
    logDebug(NAME + ' home:', 'status=' + response['statusCode'], 'exp=' + config.exp, 'hasToken=' + !!config.token);
    if (!config.exp || !config.token) {
      logError(NAME + ' home missing k_exp/k_token:', response['statusCode'], clip(html, 240));
      return null;
    }
    return config;
  }

  function fetchVerifyToken(link) {
    var response = sendRequest('POST', VERIFY_URL, formEncode({ url: link }), ajaxHeaders());
    if (!response || !response['body']) {
      logError(NAME + ' userverify empty:', 'status=' + (response && response['statusCode']));
      return '';
    }
    try {
      var payload = JSON.parse(String(response['body']));
      return payload && payload['token'] ? String(payload['token']) : '';
    } catch (e) {
      logError(NAME + ' userverify not json:', response['statusCode'], clip(response['body'], 200));
      return '';
    }
  }

  function decodeV2Html(script) {
    var captured = '';
    var element = {};
    Object.defineProperty(element, 'innerHTML', {
      set: function (value) {
        captured = String(value);
      },
      get: function () {
        return captured;
      },
    });
    var fakeDocument = {
      getElementById: function () {
        return element;
      },
      querySelector: function () {
        return element;
      },
    };
    try {
      new Function('document', 'window', script)(fakeDocument, { document: fakeDocument });
    } catch (e) {
      logError(NAME + ' v2 eval failed:', e && e.message);
    }
    return captured;
  }

  function attr(tag, name) {
    var match = String(tag || '').match(new RegExp('\\s' + name + '\\s*=\\s*"([^"]*)"', 'i'));
    return match ? decodeHtml(match[1]) : '';
  }

  function buildNodes(html) {
    var blocks = String(html || '').split(/<div class="download-items">/i).slice(1);
    var nodes = [];
    var seen = {};
    for (var i = 0; i < blocks.length; i++) {
      var block = blocks[i];
      var imgTag = (block.match(/<img\b[^>]*>/i) || [''])[0];
      var thumb = attr(imgTag, 'data-src') || attr(imgTag, 'src');
      if (thumb && !isHttpUrl(thumb)) thumb = '';
      var downloadUrl = '';
      var title = '';
      var anchors = block.match(/<a\b[^>]*>/gi) || [];
      for (var j = 0; j < anchors.length; j++) {
        var href = attr(anchors[j], 'href');
        var anchorTitle = attr(anchors[j], 'title');
        if (!isHttpUrl(href) || /thumbnail|other/i.test(anchorTitle)) continue;
        downloadUrl = href;
        title = anchorTitle;
        break;
      }
      // 图片的分辨率下拉框按从大到小排列
      var option = block.match(/<option\b[^>]*value="(https?:[^"]+)"/i);
      if (option) downloadUrl = decodeHtml(option[1]);
      if (!downloadUrl || seen[downloadUrl]) {
        logDebug(NAME + ' item skipped:', i);
        continue;
      }
      seen[downloadUrl] = 1;
      var isVideo = /video/i.test(title) || (!title && /icon-dlvideo/i.test(block));
      var header = {};
      header['Referer'] = ORIGIN + '/';
      header['User-Agent'] = USER_AGENT;
      nodes.push({
        isVideo: isVideo,
        itemId: String(nodes.length),
        mediaUrl: downloadUrl,
        displayUrl: thumb || downloadUrl,
        downloadUrl: downloadUrl,
        originalUrl: downloadUrl,
        originalDisplayUrl: thumb || downloadUrl,
        label: isVideo ? 'Download Video' : 'Download Photo',
        downloadHeader: JSON.stringify(header),
      });
      logDebug(NAME + ' node:', nodes.length - 1, isVideo ? 'video' : 'photo', clip(downloadUrl, 120));
    }
    return nodes;
  }

  function extractUsername(link) {
    var story = String(link || '').match(/instagram\.com\/stories\/([^\/?#]+)/i);
    if (story && story[1] && story[1].toLowerCase() !== 'highlights') return story[1];
    return '';
  }

  function normalizeLink(input) {
    var text = trim(input);
    if (isHttpUrl(text)) return text;
    if (/^@?[A-Za-z0-9._]+$/.test(text)) return 'https://www.instagram.com/stories/' + text.replace(/^@/, '') + '/';
    return '';
  }

  function parse(input) {
    try {
      var link = normalizeLink(input);
      logDebug(NAME + ' parse input:', input, 'link=' + link);
      if (!link) {
        logError(NAME + ' return empty: invalid input', input);
        return '';
      }
      var config = loadPageConfig();
      if (!config) return '';
      var cftoken = fetchVerifyToken(link);
      logDebug(NAME + ' cftoken:', cftoken ? 'ok' : '(empty)');
      var response = sendRequest(
        'POST',
        config.searchUrl,
        formEncode({
          k_exp: config.exp,
          k_token: config.token,
          q: link,
          t: 'media',
          lang: config.lang,
          v: 'v2',
          cftoken: cftoken,
          html: '',
        }),
        ajaxHeaders()
      );
      if (!response || !response['body']) {
        logError(NAME + ' search empty:', 'status=' + (response && response['statusCode']));
        return '';
      }
      var text = String(response['body']);
      logDebug(NAME + ' search:', 'status=' + response['statusCode'], 'len=' + text.length, clip(text, 200));
      var payload = null;
      try {
        payload = JSON.parse(text);
      } catch (parseError) {
        logError(NAME + ' search not json:', response['statusCode'], clip(text, 240));
        return '';
      }
      if (!payload || payload['status'] !== 'ok' || payload['mess'] || !payload['data']) {
        logError(NAME + ' search error:', response['statusCode'], payload && payload['mess'], clip(text, 240));
        return '';
      }
      var data = String(payload['data']);
      var html = payload['v'] === 'v1' || /<ul\b|<div\b/i.test(data) ? data : decodeV2Html(data);
      var nodes = buildNodes(html);
      if (!nodes.length) {
        logError(NAME + ' return empty: no media', 'v=' + payload['v'], clip(html || data, 240));
        return '';
      }
      var result = {
        parseClient: NAME,
        source: config.searchUrl,
        basicInfo: {
          displayUrl: nodes[0]['displayUrl'],
          caption: '',
          takenAtTimestampInSeconds: 0,
          commentCount: -1,
          starCount: -1,
        },
        userProfile: {
          userName: extractUsername(link),
          fullName: '',
          profilePicUrl: '',
          ownerId: '',
        },
        nodes: nodes,
      };
      logDebug(NAME + ' success:', result['userProfile']['userName'], 'nodes=' + nodes.length);
      return JSON.stringify(result);
    } catch (e) {
      logError(NAME + ' parse failed:', e && e.message, e && e.stack);
      return '';
    }
  }

  return parse(getUrl());
}

runSaveinstaToDownloaderParse();
