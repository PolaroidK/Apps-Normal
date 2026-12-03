/* Öffentliche Facebook-Videos aus Seitendaten lesen. Kein Login und kein Ausführen fremder Skripte. */
(function facebookPublic() {
  'use strict';
  var input = String(atlasJsInput || '');
  var hosts = ['facebook.com', 'www.facebook.com', 'm.facebook.com', 'web.facebook.com',
    'mbasic.facebook.com', 'fb.watch', 'www.fb.watch'];

  function facebookUrl(value) {
    try {
      var url = new URL(value);
      return url.protocol === 'https:' && !url.username && !url.password && !url.port
        && hosts.indexOf(url.hostname.toLowerCase()) >= 0 ? url.href : '';
    } catch (ignored) { return ''; }
  }

  function videoId(value) {
    try {
      var url = new URL(value);
      var match = url.pathname.match(/\/reels?\/(\d+)(?:\/|$)/)
        || url.pathname.match(/\/videos\/(?:[^/]+\/)?(\d+)(?:\/|$)/);
      var id = match ? match[1] : url.searchParams.get('v');
      return /^\d+$/.test(id || '') ? id : '';
    } catch (ignored) { return ''; }
  }

  function entities(value) {
    return String(value || '').replace(/&amp;/g, '&').replace(/&quot;/g, '"')
      .replace(/&#(?:39|x27);/gi, "'").replace(/&#x2f;/gi, '/');
  }

  function attribute(tag, name) {
    var match = tag.match(new RegExp('\\s' + name + '\\s*=\\s*(["\x27])([\\s\\S]*?)\\1', 'i'));
    return match ? entities(match[2]) : '';
  }

  function canonical(html) {
    var tags = html.match(/<(?:meta|link)\b[^>]*>/gi) || [];
    for (var i = 0; i < tags.length; i++) {
      var name = attribute(tags[i], 'property').toLowerCase();
      var rel = attribute(tags[i], 'rel').toLowerCase();
      if (name !== 'og:url' && rel !== 'canonical') continue;
      var address = facebookUrl(attribute(tags[i], name ? 'content' : 'href'));
      if (address && videoId(address)) return address;
    }
    return '';
  }

  function request(address) {
    try {
      var result = fetch2('GET', address, { headers: {
        'User-Agent': 'facebookexternalhit/1.1', 'Accept': 'text/html',
        'Accept-Language': 'en-US,en;q=0.9', 'Referer': 'https://www.facebook.com/'
      } });
      return typeof result === 'string' ? JSON.parse(result) : result;
    } catch (ignored) { return null; }
  }

  function extract(html, targetId) {
    var choices = [];
    var visited = 0;
    function add(value, quality) {
      if (typeof value !== 'string') return;
      try {
        var url = new URL(entities(value));
        var host = url.hostname.toLowerCase();
        if (url.protocol !== 'https:' || url.username || url.password || url.port
            || !(host === 'fbcdn.net' || host.endsWith('.fbcdn.net'))
            || /\.(?:mpd|m3u8)(?:$|\?)/i.test(url.href)) return;
        choices.push({ url: url.href, quality: quality });
      } catch (ignored) { /* Keine fremden oder ungültigen Downloadziele übernehmen. */ }
    }

    function walk(value, inheritedId, depth) {
      if (++visited > 200000 || depth > 70 || value == null) return;
      if (typeof value === 'string') {
        if (value.length < 4 * 1024 * 1024 && /^[\[{]/.test(value)
            && /(?:browser_native_|playable_url|progressive_url)/.test(value)) {
          try { walk(JSON.parse(value), inheritedId, depth + 1); } catch (ignored) { }
        }
        return;
      }
      if (typeof value !== 'object') return;
      if (Array.isArray(value)) {
        for (var a = 0; a < value.length; a++) walk(value[a], inheritedId, depth + 1);
        return;
      }
      var ownId = value.videoId || value.video_id || value.id;
      var currentId = /^\d+$/.test(String(ownId || '')) ? String(ownId) : inheritedId;
      if (currentId === targetId) {
        ['browser_native_hd_url', 'playable_url_quality_hd', 'hd_src', 'hd_src_no_ratelimit']
          .forEach(function (key) { add(value[key], 30); });
        ['browser_native_sd_url', 'playable_url', 'sd_src', 'sd_src_no_ratelimit']
          .forEach(function (key) { add(value[key], 20); });
        if (value.progressive_url) {
          var metadata = value.metadata || {};
          add(value.progressive_url, /hd|1080|720/i.test(String(metadata.quality || '')) ? 30 : 20);
        }
      }
      Object.keys(value).forEach(function (key) { walk(value[key], currentId, depth + 1); });
    }

    var scripts = /<script\b[^>]*>([\s\S]*?)<\/script\s*>/gi;
    var match;
    while ((match = scripts.exec(html)) && visited <= 200000) {
      var source = match[1].trim();
      if (!/^[\[{]/.test(source)) continue;
      try { walk(JSON.parse(source), '', 0); } catch (ignored) { }
    }
    choices.sort(function (left, right) { return right.quality - left.quality; });
    return choices.length ? choices[0].url : '';
  }

  if (!facebookUrl(input)) return '';
  var targetId = videoId(input);
  var pages = [input];
  var requested = {};
  for (var i = 0; i < pages.length && i < 3; i++) {
    var address = pages[i];
    if (requested[address]) continue;
    requested[address] = true;
    var response = request(address);
    if (!response || response.statusCode !== 200 || typeof response.body !== 'string') continue;
    var html = response.body;
    var page = canonical(html);
    var discovered = videoId(page) || videoId(response.url || '');
    if (!targetId) targetId = discovered;
    if (!targetId) continue;
    var media = extract(html, targetId);
    if (media) return JSON.stringify({ parseClient: 'facebook-public', nodes: [
      { itemId: targetId, isVideo: true, mediaUrl: media }
    ] });
    if (pages.length === 1) {
      pages.push('https://www.facebook.com/watch/?v=' + targetId);
      pages.push('https://www.facebook.com/video.php?v=' + targetId);
    }
  }
  return '';
})();
