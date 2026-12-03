/*
 * Instagram NoLogin5 reel/post parser for QuickJS.
 * Based on NoLogin4. Reel and post only. Stories are rejected.
 *
 * 1. homepage cookie / csrf / LSD
 * 2. sessionid present → GET /api/v1/media/{pk}/info/
 *    login redirect drops the session and continues anonymously
 * 3. ruling; CSRF is sent only when ruling status is ok
 * 4. POST /api/graphql Polar is (media_id + doc_id=27130156389949648)
 * 5. fallback GET /p/{shortcode}/ and extract Relay data-sjs
 * Images and videos are the largest width*height candidate.
 */
;
function runInstagramNoLogin5PolarisParse() {
  'use strict';

  var HOME_URL = 'https://www.instagram.com/';
  var GRAPHQL_URL = 'https://www.instagram.com/api/graphql';
  var DOC_ID = '27130156389949648';
  var FRIENDLY_NAME = 'PolarisLoggedOutDesktopWWWPostRootContentQuery';
  var DEFAULT_APP_ID = '936619743392459';
  var DEFAULT_USER_AGENT =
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

  function trimText(value) {
    return String(value || '').replace(/^\s+|\s+$/g, '');
  }

  function unescapeUrl(url) {
    var text = String(url || '');
    if (!text) return '';
    text = text.replace(/<!\[CDATA\[/g, '').replace(/\]\]>/g, '');
    var i;
    for (i = 0; i < 3; i++) {
      if (
        text.indexOf('&amp;') < 0 &&
        text.indexOf('&gt;') < 0 &&
        text.indexOf('&lt;') < 0 &&
        text.indexOf('&quot;') < 0
      ) {
        break;
      }
      text = text.replace(/&amp;/g, '&');
      text = text.replace(/&gt;/g, '>');
      text = text.replace(/&lt;/g, '<');
      text = text.replace(/&quot;/g, '"');
      text = text.replace(/&#39;/g, "'");
      text = text.replace(/&#x27;/g, "'");
    }
    return trimText(text);
  }

  function downloadHeaderJson(referer) {
    return JSON.stringify({
      'Referer': referer || HOME_URL,
      'Origin': 'https://www.instagram.com',
      'User-Agent': DEFAULT_USER_AGENT,
    });
  }

  function pageUrlFor(input, shortcode) {
    var text = String(input || '');
    var hash = text.indexOf('#');
    if (hash >= 0) text = text.slice(0, hash);
    if (text.toLowerCase().indexOf('instagram.com') >= 0) return text;
    return 'https://www.instagram.com/p/' + shortcode + '/';
  }

  function parseJson(text) {
    try {
      return JSON.parse(String(text || ''));
    } catch (e) {
      return null;
    }
  }

  function parseHeaders(raw) {
    if (!raw) return {};
    if (typeof raw === 'object') return raw;
    try {
      return JSON.parse(String(raw)) || {};
    } catch (e) {
      return {};
    }
  }

  function sendRequest(method, url, body, headers) {
    var options = {
      'method': method,
      'headers': headers || {},
    };
    if (body) options['body'] = body;
    try {
      if (typeof fetch2 !== 'undefined') {
        var raw = fetch2(method, url, options);
        var res = JSON.parse(raw);
        return {
          'url': res['url'] || url,
          'statusCode': Number(res['statusCode'] || 0),
          'headers': parseHeaders(res['headers']),
          'body': res['body'] || '',
        };
      }
      return {
        'url': url,
        'statusCode': 0,
        'headers': {},
        'body': fetch(url, options),
      };
    } catch (e) {
      logError('instagram nologin5 request failed:', e && e.message, e && e.stack);
      return null;
    }
  }

  function headerValue(headers, name) {
    if (!headers) return '';
    var target = String(name || '').toLowerCase();
    var key;
    for (key in headers) {
      if (Object.prototype.hasOwnProperty.call(headers, key) && String(key).toLowerCase() === target) {
        return headers[key];
      }
    }
    return '';
  }

  function splitSetCookie(value) {
    if (!value) return [];
    if (typeof value.length === 'number' && typeof value !== 'string') return value;
    var text = String(value || '');
    var parts = [];
    var start = 0;
    var i;
    for (i = 0; i < text.length; i++) {
      if (text.charAt(i) === ',') {
        var rest = text.slice(i + 1);
        var eq = rest.indexOf('=');
        var semi = rest.indexOf(';');
        if (eq > 0 && (semi < 0 || eq < semi)) {
          parts.push(text.slice(start, i));
          start = i + 1;
        }
      }
    }
    parts.push(text.slice(start));
    return parts;
  }

  function cookieJarFromString(cookie) {
    var jar = {};
    var parts = String(cookie || '').split(';');
    var i;
    for (i = 0; i < parts.length; i++) {
      var part = trimText(parts[i]);
      var eq = part.indexOf('=');
      if (eq > 0) jar[part.slice(0, eq)] = part.slice(eq + 1);
    }
    return jar;
  }

  function jarToCookie(jar) {
    var parts = [];
    var key;
    for (key in jar) {
      if (Object.prototype.hasOwnProperty.call(jar, key) && jar[key]) {
        parts.push(key + '=' + jar[key]);
      }
    }
    return parts.join('; ');
  }

  function mergeSetCookies(session, headers) {
    var jar = cookieJarFromString(session.cookie);
    var arr = splitSetCookie(headerValue(headers, 'set-cookie'));
    var i;
    for (i = 0; i < arr.length; i++) {
      var pair = trimText(String(arr[i] || '').split(';')[0]);
      var eq = pair.indexOf('=');
      if (eq <= 0) continue;
      var name = pair.slice(0, eq);
      var value = pair.slice(eq + 1);
      if (!name || !value) continue;
      jar[name] = value;
      if (name.toLowerCase() === 'csrftoken') session.csrf = value;
    }
    session.cookie = jarToCookie(jar);
    if (!session.csrf) session.csrf = getCookieValue(session.cookie, 'csrftoken');
  }

  function getCookieValue(cookie, key) {
    var parts = String(cookie || '').split(';');
    var i;
    for (i = 0; i < parts.length; i++) {
      var part = trimText(parts[i]);
      if (part.indexOf(key + '=') === 0) return part.slice(key.length + 1);
    }
    return '';
  }

  function buildRequestBody(params) {
    var parts = [];
    var key;
    for (key in params) {
      if (Object.prototype.hasOwnProperty.call(params, key)) {
        parts.push(encodeURIComponent(key) + '=' + encodeURIComponent(String(params[key])));
      }
    }
    return parts.join('&');
  }

  function pathOf(url) {
    var text = String(url || '');
    var start = text.indexOf('://');
    start = start >= 0 ? text.indexOf('/', start + 3) : text.indexOf('/');
    if (start < 0) return '/' + text;
    var end = text.length;
    var q = text.indexOf('?', start);
    var h = text.indexOf('#', start);
    if (q >= 0 && q < end) end = q;
    if (h >= 0 && h < end) end = h;
    return text.slice(start, end);
  }

  function extractShortcode(input) {
    var text = trimText(input);
    var path = pathOf(text).toLowerCase();
    if (path.indexOf('/stories/') >= 0 || path.indexOf('/audio/') >= 0 || path.indexOf('/highlights/') >= 0) {
      return '';
    }
    var segments = pathOf(text).split('/');
    var i;
    for (i = 0; i < segments.length - 1; i++) {
      var item = segments[i].toLowerCase();
      if (item === 'p' || item === 'tv' || item === 'reel' || item === 'reels') {
        var code = segments[i + 1] || '';
        if (!code || code.indexOf('?') >= 0) return '';
        return code;
      }
    }
    if (text.indexOf('instagram.com') >= 0 || text.indexOf('/') >= 0) return '';
    return text.replace(/^\/+|\/+$/g, '');
  }

  function isAllDigits(text) {
    if (!text) return false;
    var i;
    for (i = 0; i < text.length; i++) {
      var code = text.charCodeAt(i);
      if (code < 48 || code > 57) return false;
    }
    return true;
  }

  function base64UrlCharValue(ch) {
    var code = ch.charCodeAt(0);
    if (code >= 65 && code <= 90) return code - 65;
    if (code >= 97 && code <= 122) return code - 97 + 26;
    if (code >= 48 && code <= 57) return code - 48 + 52;
    if (ch === '-') return 62;
    if (ch === '_') return 63;
    return -1;
  }

  function decimalMultiplyAdd(decimal, multiplier, add) {
    var carry = add;
    var out = '';
    var i;
    for (i = decimal.length - 1; i >= 0; i--) {
      var n = Number(decimal.charAt(i)) * multiplier + carry;
      out = String(n % 10) + out;
      carry = Math.floor(n / 10);
    }
    while (carry > 0) {
      out = String(carry % 10) + out;
      carry = Math.floor(carry / 10);
    }
    out = out.replace(/^0+/, '');
    return out || '0';
  }

  function shortcodeToPk(shortcode) {
    var code = String(shortcode || '');
    if (code.length > 28) code = code.slice(0, code.length - 28);
    if (!code) return '';
    if (isAllDigits(code)) return code;
    var value = '0';
    var i;
    for (i = 0; i < code.length; i++) {
      var digit = base64UrlCharValue(code.charAt(i));
      if (digit < 0) return '';
      value = decimalMultiplyAdd(value, 64, digit);
    }
    return value;
  }

  function canonicalReferer(url, shortcode) {
    return pageUrlFor(url, shortcode);
  }

  function extractBalancedObject(text, objectStart) {
    var depth = 0;
    var inString = false;
    var quote = '';
    var escaped = false;
    var index;
    for (index = objectStart; index < text.length; index++) {
      var ch = text.charAt(index);
      if (inString) {
        if (escaped) {
          escaped = false;
        } else if (ch === '\\') {
          escaped = true;
        } else if (ch === quote) {
          inString = false;
        }
        continue;
      }
      if (ch === '"' || ch === '\'') {
        inString = true;
        quote = ch;
        continue;
      }
      if (ch === '{') depth += 1;
      if (ch === '}') {
        depth -= 1;
        if (depth === 0) return text.slice(objectStart, index + 1);
      }
    }
    return '';
  }

  function extractLsd(html) {
    var text = String(html || '');
    var marker = 'id="__eqmc"';
    var idx = text.indexOf(marker);
    if (idx < 0) idx = text.indexOf("id='__eqmc'");
    if (idx >= 0) {
      var gt = text.indexOf('>', idx);
      if (gt >= 0) {
        var start = text.indexOf('{', gt);
        if (start >= 0) {
          var blob = extractBalancedObject(text, start);
          var json = parseJson(blob);
          if (json && json['l']) return String(json['l']);
        }
      }
    }
    var lsdMarker = '["LSD",[],{"token":"';
    var lsdIdx = text.indexOf(lsdMarker);
    if (lsdIdx >= 0) {
      var from = lsdIdx + lsdMarker.length;
      var end = text.indexOf('"', from);
      if (end > from) return text.slice(from, end);
    }
    return '';
  }

  function isObject(value) {
    return value && typeof value === 'object' && Object.prototype.toString.call(value) !== '[object Array]';
  }

  function isArray(value) {
    return value && typeof value === 'object' && Object.prototype.toString.call(value) === '[object Array]';
  }

  function findObjectByKey(node, key, depth) {
    if (!node || depth > 14) return null;
    if (typeof node !== 'object') return null;
    var i;
    var k;
    if (isArray(node)) {
      for (i = 0; i < node.length; i++) {
        var found = findObjectByKey(node[i], key, depth + 1);
        if (found) return found;
      }
      return null;
    }
    if (isObject(node[key])) return node[key];
    for (k in node) {
      if (Object.prototype.hasOwnProperty.call(node, k)) {
        var nested = findObjectByKey(node[k], key, depth + 1);
        if (nested) return nested;
      }
    }
    return null;
  }

  function isProductMedia(media) {
    if (!isObject(media)) return false;
    return !!(media['video_versions'] || media['video_dash_manifest'] || media['carousel_media'] || media['image_versions2']);
  }

  function extractProduct(root) {
    if (!root) return null;
    var data = isObject(root['data']) ? root['data'] : root;
    var polaris = (isObject(data) && isObject(data['xig_polaris_media']))
      ? data['xig_polaris_media']
      : findObjectByKey(root, 'xig_polaris_media');
    if (polaris && isObject(polaris['if_not_gated_logged_out'])) return polaris['if_not_gated_logged_out'];
    if (isProductMedia(polaris)) return polaris;
    return findObjectByKey(root, 'if_not_gated_logged_out');
  }

  function extractDataSjsBlobs(html) {
    var blobs = [];
    var text = String(html || '');
    var searchFrom = 0;
    while (true) {
      var marker = text.indexOf('data-sjs', searchFrom);
      if (marker < 0) break;
      var tagEnd = text.indexOf('>', marker);
      if (tagEnd < 0) break;
      var start = tagEnd + 1;
      while (start < text.length && (text.charAt(start) === ' ' || text.charAt(start) === '\n' || text.charAt(start) === '\r' || text.charAt(start) === '\t')) {
        start += 1;
      }
      if (start >= text.length || text.charAt(start) !== '{') {
        searchFrom = tagEnd + 1;
        continue;
      }
      var blob = extractBalancedObject(text, start);
      if (blob.indexOf('xig_polaris_media') >= 0 || blob.indexOf('if_not_gated_logged_out') >= 0) {
        blobs.push(blob);
      }
      searchFrom = start + blob.length;
    }
    return blobs;
  }

  function extractProductFromHtml(html) {
    var blobs = extractDataSjsBlobs(html);
    var i;
    for (i = 0; i < blobs.length; i++) {
      var root = parseJson(blobs[i]);
      var product = extractProduct(root);
      if (product) return product;
    }
    var markerIndex = String(html || '').indexOf('"xig_polaris_media"');
    if (markerIndex >= 0) {
      var start = String(html).lastIndexOf('{', markerIndex);
      if (start >= 0) {
        var blob = extractBalancedObject(String(html), start);
        return extractProduct(parseJson(blob));
      }
    }
    return null;
  }

  function areaScore(item) {
    var width = Number(item && item['width'] || 0);
    var height = Number(item && item['height'] || 0);
    if (width > 0 && height > 0) return width * height;
    return 0;
  }

  function bestUrlFromList(list) {
    var bestUrl = '';
    var bestScore = -1;
    var i;
    if (!list || !list.length) return '';
    for (i = 0; i < list.length; i++) {
      var item = list[i];
      if (!item || !item['url']) continue;
      var score = areaScore(item);
      if (!bestUrl || score > bestScore) {
        bestScore = score;
        bestUrl = item['url'];
      }
    }
    return bestUrl;
  }

  function dashVideoUrl(media) {
    var xml = String(media && media['video_dash_manifest'] || '');
    if (!xml) return '';
    var bestUrl = '';
    var bestScore = -1;
    var from = 0;
    while (from < xml.length) {
      var rep = xml.indexOf('<Representation', from);
      if (rep < 0) break;
      var repEnd = xml.indexOf('</Representation>', rep);
      if (repEnd < 0) break;
      var block = xml.slice(rep, repEnd);
      var widthKey = block.indexOf('width="');
      var heightKey = block.indexOf('height="');
      var width = 0;
      var height = 0;
      if (widthKey >= 0) width = Number(block.slice(widthKey + 7, block.indexOf('"', widthKey + 7))) || 0;
      if (heightKey >= 0) height = Number(block.slice(heightKey + 8, block.indexOf('"', heightKey + 8))) || 0;
      var baseKey = block.indexOf('<BaseURL>');
      var baseEnd = baseKey >= 0 ? block.indexOf('</BaseURL>', baseKey) : -1;
      if (baseKey >= 0 && baseEnd > baseKey) {
        var url = block.slice(baseKey + 9, baseEnd);
        var score = width > 0 && height > 0 ? width * height : 0;
        if (url && (!bestUrl || score > bestScore)) {
          bestScore = score;
          bestUrl = url;
        }
      }
      from = repEnd + 16;
    }
    return bestUrl;
  }

  function firstImageUrl(media) {
    var imageVersions = media && media['image_versions2'];
    var best = bestUrlFromList(imageVersions && imageVersions['candidates']);
    return unescapeUrl(
      best ||
      (media && media['display_url']) ||
      (media && media['display_uri']) ||
      (media && media['thumbnail_src']) ||
      ''
    );
  }

  function firstVideoUrl(media) {
    var bestUrl = bestUrlFromList(media && media['video_versions']);
    if (!bestUrl) bestUrl = dashVideoUrl(media);
    if (!bestUrl) bestUrl = (media && (media['video_url'] || media['url'])) || '';
    return unescapeUrl(bestUrl);
  }

  function captionText(media) {
    if (!media) return '';
    var caption = media['caption'];
    if (caption && caption['text']) return caption['text'];
    return '';
  }

  function parseOwner(user) {
    user = user || {};
    return {
      'profilePicUrl': user['profile_pic_url'] || '',
      'userName': user['username'] || '',
      'fullName': user['full_name'] || '',
      'ownerId': String(user['pk'] || user['id'] || ''),
      'isPrivate': !!user['is_private'],
    };
  }

  function parseNode(media, index, referer) {
    if (!media) return null;
    var imageUrl = firstImageUrl(media);
    var videoUrl = firstVideoUrl(media);
    var isVideo = !!videoUrl || Number(media['media_type'] || 0) === 2 || media['is_video'] === true;
    var mediaUrl = isVideo ? videoUrl : imageUrl;
    if (!mediaUrl && !imageUrl) return null;
    return {
      'isVideo': isVideo,
      'mediaUrl': mediaUrl || '',
      'displayUrl': imageUrl || '',
      'thumbnailUrl': imageUrl || '',
      'downloadUrl': mediaUrl || '',
      'originalUrl': mediaUrl || '',
      'itemId': String(media['id'] || media['pk'] || media['code'] || media['shortcode'] || index),
      'duration': Number(media['video_duration'] || 0),
      'isSilent': media['has_audio'] === false ? 1 : 0,
      'downloadHeader': downloadHeaderJson(referer),
    };
  }

  function mediaChildren(media) {
    if (!media) return [];
    if (media['carousel_media'] && media['carousel_media'].length) return media['carousel_media'];
    return [media];
  }

  function buildInsPostData(media, source, referer) {
    var items = mediaChildren(media);
    var nodes = [];
    var i;
    for (i = 0; i < items.length; i++) {
      var node = parseNode(items[i], i, referer);
      if (node) nodes.push(node);
    }
    if (!nodes.length) return null;
    var owner = media['user'] || media['owner'] || {};
    var imageUrl = firstImageUrl(media) || nodes[0]['displayUrl'];
    return {
      'parseClient': 'quickjs(instagram-nologin5-polaris)',
      'source': source || '',
      'basicInfo': {
        'id': String(media['id'] || media['pk'] || ''),
        'displayUrl': imageUrl || '',
        'takenAtTimestampInSeconds': Number(media['taken_at'] || media['taken_at_timestamp'] || 0),
        'caption': captionText(media),
        'commentCount': Number(media['comment_count'] || -1),
        'starCount': Number(media['like_count'] || -1),
      },
      'userProfile': parseOwner(owner),
      'nodes': nodes,
    };
  }

  function diagnoseGraphql(json, text) {
    if (!json) {
      if (trimText(text).indexOf('<') === 0) return 'nl5:gql_html';
      return 'nl5:gql_json_bad';
    }
    var errors = json['errors'];
    if (errors && errors.length) {
      var message = errors[0] && errors[0]['message'] ? String(errors[0]['message']) : '';
      return 'nl5:gql_err:' + message.slice(0, 40);
    }
    var data = json['data'];
    if (!data) return 'nl5:gql_no_data';
    if (!data['xig_polaris_media']) {
      var keys = [];
      var key;
      for (key in data) {
        if (Object.prototype.hasOwnProperty.call(data, key)) keys.push(key);
      }
      return 'nl5:gql_no_polaris:keys=' + keys.slice(0, 8).join(',');
    }
    if (!data['xig_polaris_media']['if_not_gated_logged_out']) return 'nl5:gql_gated';
    return 'nl5:gql_product_empty';
  }

  function applySessionHeaders(headers, session) {
    if (session.cookie) headers['cookie'] = session.cookie;
    if (session.csrf) headers['x-csrftoken'] = session.csrf;
    if (session.lsd) headers['x-fb-lsd'] = session.lsd;
    return headers;
  }

  function bootstrapSession() {
    var session = { 'cookie': '', 'csrf': '', 'lsd': '' };
    if (typeof atlasInstagramCookie !== 'undefined' && atlasInstagramCookie) {
      session.cookie = String(atlasInstagramCookie);
      session.csrf = getCookieValue(session.cookie, 'csrftoken');
    }
    var res = sendRequest('GET', HOME_URL, '', {
      'accept': 'text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8',
      'accept-language': 'en-GB,en;q=0.9',
      'user-agent': DEFAULT_USER_AGENT,
    });
    if (res) {
      mergeSetCookies(session, res['headers']);
      session.lsd = extractLsd(res['body']);
    }
    logDebug(
      'instagram nologin5 session cookie=' + !!session.cookie +
      ' csrf=' + !!session.csrf +
      ' lsd=' + !!session.lsd
    );
    return session;
  }

  function apiHeaders(referer, session) {
    return applySessionHeaders({
      'accept': '*/*',
      'origin': 'https://www.instagram.com',
      'referer': referer || HOME_URL,
      'user-agent': DEFAULT_USER_AGENT,
      'x-ig-app-id': DEFAULT_APP_ID,
      'x-asbd-id': '359341',
      'x-ig-www-claim': '0',
    }, session);
  }

  function isLoginRedirect(res) {
    var url = String(res && res['url'] || '');
    return url.indexOf('/accounts/login') >= 0;
  }

  function dropSessionId(session) {
    var jar = cookieJarFromString(session.cookie);
    delete jar['sessionid'];
    session.cookie = jarToCookie(jar);
  }

  function fetchMediaInfo(mediaId, referer, session) {
    var url = 'https://www.instagram.com/api/v1/media/' + mediaId + '/info/';
    var res = sendRequest('GET', url, '', apiHeaders(referer, session));
    if (res) mergeSetCookies(session, res['headers']);
    return res;
  }

  function productFromMediaInfo(json) {
    var items = json && json['items'];
    if (items && items.length && isObject(items[0])) return items[0];
    return null;
  }

  function fetchRuling(mediaId, session) {
    var url = 'https://www.instagram.com/api/v1/web/get_ruling_for_content/?content_type=MEDIA&target_id=' + encodeURIComponent(mediaId);
    var headers = apiHeaders(HOME_URL, session);
    delete headers['x-csrftoken'];
    var res = sendRequest('GET', url, '', headers);
    if (res) mergeSetCookies(session, res['headers']);
    var json = res ? parseJson(res['body']) : null;
    if (!json || json['status'] !== 'ok') session.csrf = '';
    return res;
  }

  function fetchGraphql(mediaId, referer, session) {
    var headers = applySessionHeaders({
      'accept': '*/*',
      'accept-language': 'en-GB,en;q=0.9',
      'content-type': 'application/x-www-form-urlencoded',
      'origin': 'https://www.instagram.com',
      'referer': referer,
      'user-agent': DEFAULT_USER_AGENT,
      'x-ig-app-id': DEFAULT_APP_ID,
      'x-asbd-id': '359341',
      'x-ig-www-claim': '0',
      'x-fb-friendly-name': FRIENDLY_NAME,
      'x-requested-with': 'XMLHttpRequest',
      'sec-fetch-mode': 'cors',
      'sec-fetch-site': 'same-origin',
    }, session);
    var body = buildRequestBody({
      'lsd': session.lsd || '',
      'fb_api_caller_class': 'RelayModern',
      'fb_api_req_friendly_name': FRIENDLY_NAME,
      'server_timestamps': 'true',
      'variables': JSON.stringify({ 'media_id': mediaId }),
      'doc_id': DOC_ID,
    });
    var res = sendRequest('POST', GRAPHQL_URL, body, headers);
    if (res) mergeSetCookies(session, res['headers']);
    return res;
  }

  function fetchWebpage(pageUrl, session) {
    var headers = {
      'accept': 'text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8',
      'accept-language': 'en-GB,en;q=0.9',
      'user-agent': DEFAULT_USER_AGENT,
      'sec-fetch-dest': 'document',
      'sec-fetch-mode': 'navigate',
      'sec-fetch-site': 'none',
    };
    if (session.cookie) headers['cookie'] = session.cookie;
    return sendRequest('GET', pageUrl, '', headers);
  }

  function tryParse(input, shortcode, mediaId) {
    var session = bootstrapSession();
    var referer = canonicalReferer(input, shortcode);
    if (getCookieValue(session.cookie, 'sessionid')) {
      var info = fetchMediaInfo(mediaId, referer, session);
      if (info && isLoginRedirect(info)) {
        logDebug('instagram nologin5 media info login redirect');
        dropSessionId(session);
      } else if (info && info['statusCode'] >= 200 && info['statusCode'] < 300) {
        var infoProduct = productFromMediaInfo(parseJson(info['body']));
        var infoParsed = buildInsPostData(infoProduct, 'media_info', referer);
        if (infoParsed) return JSON.stringify(infoParsed);
        logDebug('instagram nologin5 media info empty');
      } else {
        logDebug('instagram nologin5 media info fail:', info && info['statusCode']);
      }
    }
    try {
      fetchRuling(mediaId, session);
    } catch (e) {
      logDebug('instagram nologin5 ruling skipped:', e && e.message);
      session.csrf = '';
    }

    var graphql = fetchGraphql(mediaId, referer, session);
    var graphqlJson = graphql ? parseJson(graphql['body']) : null;
    var graphqlStatus = graphql ? graphql['statusCode'] : 0;
    if (graphqlStatus >= 200 && graphqlStatus < 300 && graphqlJson) {
      var product = extractProduct(graphqlJson);
      var parsed = buildInsPostData(product, 'xig_polaris_media', referer);
      if (parsed) return JSON.stringify(parsed);
      logDebug('instagram nologin5 graphql empty:', diagnoseGraphql(graphqlJson, graphql && graphql['body']));
    } else {
      logDebug('instagram nologin5 graphql fail:', graphqlStatus, diagnoseGraphql(graphqlJson, graphql && graphql['body']));
    }

    var page = fetchWebpage(pageUrlFor(input, shortcode), session);
    if (!page) return '';
    if (isLoginRedirect(page)) {
      logError('instagram nologin5 webpage login redirect:', shortcode);
      return '';
    }
    var htmlProduct = extractProductFromHtml(page['body'] || '');
    var htmlParsed = buildInsPostData(htmlProduct, 'webpage_data_sjs', referer);
    if (htmlParsed) return JSON.stringify(htmlParsed);
    logError('instagram nologin5 produced no data:', shortcode, graphqlStatus);
    return '';
  }

  function parse(input) {
    try {
      var shortcode = extractShortcode(input);
      if (!shortcode || shortcode === '_atlasv_url_') return '';
      var mediaId = shortcodeToPk(shortcode);
      if (!mediaId) {
        logError('instagram nologin5 bad shortcode:', shortcode);
        return '';
      }
      logDebug('instagram nologin5 start shortcode=' + shortcode + ' mediaId=' + mediaId);
      return tryParse(input, shortcode, mediaId);
    } catch (e) {
      logError('instagram nologin5 parse failed:', e && e.message, e && e.stack);
      return '';
    }
  }

  return parse(getUrl());
}

runInstagramNoLogin5PolarisParse();
