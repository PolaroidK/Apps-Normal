/*
 * Instagram shortcode GraphQL parser for QuickJS.
 * Wrapper returns InsPostData JSON string; no Node imports, async/await,
 * optional chaining, object spread, Map, Set, Buffer, or URLSearchParams.
 *
 * Flow mirrors:
 * - scripts/instagram-shortcode-graphql.mjs
 * GraphQL / media info 失败后，再从帖子页 data-sjs 提取。
 * - InsNoLoginParser3 + ParseNetworkConfig.getNoLogin3NewRequests
 */
;
function runInstagramShortcodeGraphqlParse() {
  'use strict';

  var GRAPHQL_URL = 'https://www.instagram.com/graphql/query';
  var HOME_URL = 'https://www.instagram.com/';
  var DEFAULT_DOC_IDS = ['26130443479876713'];
  var DEFAULT_APP_ID = '936619743392459';
  var MOBILE_APP_ID = '567067343352427';
  var DEFAULT_USER_AGENT =
    'Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/142.0.0.0 Safari/537.36';
  var MOBILE_USER_AGENT =
    'Instagram 323.0.0.35.65 Android (33/13; 420dpi; 1080x2400; Google; Pixel 7; panther; google; en_US; 588138747)';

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

  function mergeHeaders(base, extra) {
    var out = {};
    var key;
    for (key in base) {
      if (Object.prototype.hasOwnProperty.call(base, key)) out[key] = base[key];
    }
    for (key in extra) {
      if (Object.prototype.hasOwnProperty.call(extra, key)) out[key] = extra[key];
    }
    return out;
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
      logError('instagram shortcode request failed:', e && e.message, e && e.stack);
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

  function cookiePairsFromHeaders(headers) {
    var setCookie = headerValue(headers, 'set-cookie');
    var arr = splitSetCookie(setCookie);
    var out = [];
    var i;
    for (i = 0; i < arr.length; i++) {
      var pair = String(arr[i] || '').split(';')[0];
      if (pair.indexOf('=') > 0) out.push(trimText(pair));
    }
    return out.join('; ');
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

  function bootstrapCookie() {
    if (typeof atlasInstagramCookie !== 'undefined' && atlasInstagramCookie) {
      return String(atlasInstagramCookie);
    }
    var res = sendRequest('GET', HOME_URL, '', {
      'accept': 'text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8',
      'accept-language': 'en-GB,en;q=0.9',
      'user-agent': DEFAULT_USER_AGENT,
    });
    return res ? cookiePairsFromHeaders(res['headers']) : '';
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
    var path = pathOf(text);
    var segments = path.split('/');
    var i;
    for (i = 0; i < segments.length - 1; i++) {
      var item = segments[i].toLowerCase();
      if (item === 'p' || item === 'tv' || item === 'reel' || item === 'reels') {
        return segments[i + 1] || '';
      }
    }
    if (text.indexOf('://') >= 0 || text.indexOf('/') >= 0) return '';
    return /^[A-Za-z0-9_-]+$/.test(text) ? text : '';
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

  function base64UrlDecodeBytes(text) {
    var clean = String(text || '');
    var bytes = [];
    var buffer = 0;
    var bits = 0;
    var i;
    for (i = 0; i < clean.length; i++) {
      var value = base64UrlCharValue(clean.charAt(i));
      if (value < 0) continue;
      buffer = (buffer << 6) | value;
      bits += 6;
      while (bits >= 8) {
        bits -= 8;
        bytes.push((buffer >> bits) & 255);
      }
    }
    return bytes;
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
    var padded = String(shortcode || '');
    while (padded.length < 12) padded = 'A' + padded;
    var bytes = base64UrlDecodeBytes(padded);
    var value = '0';
    var i;
    for (i = 0; i < bytes.length; i++) {
      value = decimalMultiplyAdd(value, 256, bytes[i]);
    }
    return value;
  }

  function variablesForDocId(shortcode, docId) {
    if (docId === '8845758582119845') {
      return JSON.stringify({
        'shortcode': shortcode,
        'child_comment_count': 3,
        'fetch_comment_count': 40,
        'parent_comment_count': 24,
        'has_threaded_comments': true,
      });
    }
    return JSON.stringify({ 'shortcode': shortcode });
  }

  function requestGraphql(shortcode, docId, cookie) {
    var referer = 'https://www.instagram.com/reel/' + shortcode + '/';
    var headers = {
      'accept': '*/*',
      'accept-language': 'en-GB,en;q=0.9',
      'cache-control': 'no-cache',
      'content-type': 'application/x-www-form-urlencoded',
      'origin': 'https://www.instagram.com',
      'referer': referer,
      'sec-fetch-mode': 'cors',
      'sec-fetch-site': 'same-origin',
      'user-agent': DEFAULT_USER_AGENT,
      'x-asbd-id': '198387',
      'x-ig-app-id': DEFAULT_APP_ID,
      'x-ig-www-claim': '0',
      'x-requested-with': 'XMLHttpRequest',
    };
    if (cookie) {
      headers['cookie'] = cookie;
      var csrf = getCookieValue(cookie, 'csrftoken');
      if (csrf) headers['x-csrftoken'] = csrf;
    }
    var body = buildRequestBody({
      'doc_id': docId,
      'variables': variablesForDocId(shortcode, docId),
    });
    var res = sendRequest('POST', GRAPHQL_URL, body, headers);
    return {
      'docId': docId,
      'status': res ? res['statusCode'] : 0,
      'json': res ? parseJson(res['body']) : null,
      'text': res ? res['body'] : '',
    };
  }

  function requestMediaInfo(shortcode, cookie) {
    var pk = shortcodeToPk(shortcode);
    var headers = {
      'accept': '*/*',
      'accept-language': 'en-US',
      'content-type': 'application/x-www-form-urlencoded; charset=UTF-8',
      'origin': 'https://www.instagram.com',
      'referer': 'https://www.instagram.com/reel/' + shortcode + '/',
      'user-agent': MOBILE_USER_AGENT,
      'x-ig-app-id': MOBILE_APP_ID,
    };
    if (cookie) {
      headers['cookie'] = cookie;
      var csrf = getCookieValue(cookie, 'csrftoken');
      if (csrf) headers['x-csrftoken'] = csrf;
    }
    var res = sendRequest('GET', 'https://i.instagram.com/api/v1/media/' + pk + '/info/', '', headers);
    return {
      'docId': 'media-info:' + pk,
      'status': res ? res['statusCode'] : 0,
      'json': res ? parseJson(res['body']) : null,
      'text': res ? res['body'] : '',
    };
  }

  function firstArrayItem(arr) {
    return arr && typeof arr.length === 'number' && arr.length > 0 ? arr[0] : null;
  }

  function findMedia(json) {
    var data = json && json['data'];
    var webInfo = data && data['xdt_api__v1__media__shortcode__web_info'];
    var webInfoItem = webInfo && firstArrayItem(webInfo['items']);
    if (webInfoItem) return { 'source': 'xdt_api__v1__media__shortcode__web_info.items[0]', 'media': webInfoItem };
    var shortcodeMedia = data && data['xdt_shortcode_media'];
    if (shortcodeMedia) return { 'source': 'xdt_shortcode_media', 'media': shortcodeMedia };
    var mediaInfoItem = json && firstArrayItem(json['items']);
    if (mediaInfoItem) return { 'source': 'items[0]', 'media': mediaInfoItem };
    return { 'source': '', 'media': null };
  }

  function bestMediaUrl(list) {
    var result = '';
    var bestArea = -1;
    var i;
    if (!list) return result;
    for (i = 0; i < list.length; i++) {
      var item = list[i];
      if (!item || !item['url']) continue;
      var area = Number(item['width'] || 0) * Number(item['height'] || 0);
      if (!result || area > bestArea) {
        result = item['url'];
        bestArea = area;
      }
    }
    return result;
  }

  function firstImageUrl(media) {
    var imageVersions = media && media['image_versions2'];
    return bestMediaUrl(imageVersions && imageVersions['candidates']) ||
      (media && media['display_url']) ||
      (media && media['display_uri']) ||
      (media && media['thumbnail_src']) ||
      '';
  }

  function firstVideoUrl(media) {
    return bestMediaUrl(media && media['video_versions']) ||
      (media && media['video_url']) ||
      (media && media['url']) ||
      '';
  }

  function captionText(media) {
    if (!media) return '';
    var caption = media['caption'];
    if (caption && caption['text']) return caption['text'];
    var edgeCaption = media['edge_media_to_caption'];
    var edges = edgeCaption && edgeCaption['edges'];
    var edge = firstArrayItem(edges);
    return edge && edge['node'] && edge['node']['text'] ? edge['node']['text'] : '';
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

  function parseNode(media, index) {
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
      'itemId': String(media['id'] || media['pk'] || media['code'] || media['shortcode'] || index),
      'duration': Number(media['video_duration'] || 0),
      'isSilent': media['has_audio'] === false ? 1 : 0,
    };
  }

  function mediaChildren(media) {
    if (!media) return [];
    if (media['carousel_media'] && media['carousel_media'].length) return media['carousel_media'];
    var sidecar = media['edge_sidecar_to_children'];
    var edges = sidecar && sidecar['edges'];
    if (edges && edges.length) {
      var out = [];
      var i;
      for (i = 0; i < edges.length; i++) {
        if (edges[i] && edges[i]['node']) out.push(edges[i]['node']);
      }
      return out;
    }
    return [media];
  }

  function buildInsPostData(media, source) {
    var items = mediaChildren(media);
    var nodes = [];
    var i;
    for (i = 0; i < items.length; i++) {
      var node = parseNode(items[i], i);
      if (node) nodes.push(node);
    }
    if (!nodes.length) return null;
    var owner = media['user'] || media['owner'] || {};
    var imageUrl = firstImageUrl(media) || nodes[0]['displayUrl'];
    return {
      'parseClient': 'quickjs(instagram-shortcode-graphql)',
      'source': source || '',
      'basicInfo': {
        'id': String(media['id'] || media['pk'] || ''),
        'displayUrl': imageUrl || '',
        'takenAtTimestampInSeconds': Number(media['taken_at'] || media['taken_at_timestamp'] || 0),
        'caption': captionText(media),
        'commentCount': Number(media['comment_count'] || (media['edge_media_to_comment'] && media['edge_media_to_comment']['count']) || -1),
        'starCount': Number(media['like_count'] || (media['edge_liked_by'] && media['edge_liked_by']['count']) || (media['edge_media_preview_like'] && media['edge_media_preview_like']['count']) || -1),
      },
      'userProfile': parseOwner(owner),
      'nodes': nodes,
    };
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

  function isObject(value) {
    return value && typeof value === 'object' && Object.prototype.toString.call(value) !== '[object Array]';
  }

  function isArray(value) {
    return value && typeof value === 'object' && Object.prototype.toString.call(value) === '[object Array]';
  }

  function findObjectByKey(node, key, depth) {
    if (depth == null) depth = 0;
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
      var product = extractProduct(parseJson(blobs[i]));
      if (product) return product;
    }
    var markerIndex = String(html || '').indexOf('"xig_polaris_media"');
    if (markerIndex >= 0) {
      var start = String(html).lastIndexOf('{', markerIndex);
      if (start >= 0) return extractProduct(parseJson(extractBalancedObject(String(html), start)));
    }
    return null;
  }

  function requestWebpage(shortcode, cookie) {
    var headers = {
      'accept': 'text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8',
      'accept-language': 'en-GB,en;q=0.9',
      'user-agent': DEFAULT_USER_AGENT,
      'sec-fetch-dest': 'document',
      'sec-fetch-mode': 'navigate',
      'sec-fetch-site': 'none',
    };
    if (cookie) headers['cookie'] = cookie;
    return sendRequest('GET', 'https://www.instagram.com/p/' + shortcode + '/', '', headers);
  }

  function tryParse(shortcode) {
    var cookie = bootstrapCookie();
    var i;
    for (i = 0; i < DEFAULT_DOC_IDS.length; i++) {
      var result = requestGraphql(shortcode, DEFAULT_DOC_IDS[i], cookie);
      var found = findMedia(result['json']);
      if (result['status'] >= 200 && result['status'] < 300 && found['media']) {
        var parsed = buildInsPostData(found['media'], found['source']);
        if (parsed) return JSON.stringify(parsed);
      }
      logDebug('instagram graphql doc failed:', DEFAULT_DOC_IDS[i], result['status']);
    }

    var mediaInfo = requestMediaInfo(shortcode, cookie);
    var infoFound = findMedia(mediaInfo['json']);
    if (mediaInfo['status'] >= 200 && mediaInfo['status'] < 300 && infoFound['media']) {
      var parsedInfo = buildInsPostData(infoFound['media'], infoFound['source']);
      if (parsedInfo) return JSON.stringify(parsedInfo);
    }
    logDebug('instagram shortcode graphql api failed:', shortcode, mediaInfo['status']);
    var page = requestWebpage(shortcode, cookie);
    if (page && String(page['url'] || '').indexOf('/accounts/login') < 0) {
      var product = extractProductFromHtml(page['body'] || '');
      var parsedPage = product ? buildInsPostData(product, 'webpage_data_sjs') : null;
      if (parsedPage) return JSON.stringify(parsedPage);
    }
    logError('instagram shortcode graphql produced no data:', shortcode, mediaInfo['status'], page && page['statusCode']);
    return '';
  }

  function parse(input) {
    try {
      var shortcode = extractShortcode(input);
      if (!shortcode || shortcode === '_atlasv_url_') return '';
      return tryParse(shortcode);
    } catch (e) {
      logError('instagram shortcode graphql parse failed:', e && e.message, e && e.stack);
      return '';
    }
  }

  return parse(getUrl());
}

runInstagramShortcodeGraphqlParse();
