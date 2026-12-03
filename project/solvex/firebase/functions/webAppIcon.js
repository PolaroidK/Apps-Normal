/**
 * Ermittelt das Icon einer Web-Anwendung.
 *
 * Läuft bewusst serverseitig: Aus dem Dashboard heraus ließe sich das Favicon
 * einer fremden Herkunft wegen CORS nicht auslesen.
 *
 * Reine Funktionen ohne Firebase-Bezug, damit sie ohne Emulator prüfbar bleiben.
 */

const crypto = require("crypto");

/** Gängige Icon-Deklarationen, absteigend nach Eignung. */
const REL_PRIORITY = [
  "apple-touch-icon-precomposed",
  "apple-touch-icon",
  "icon",
  "shortcut icon",
];

/** Bildtypen, die als Icon akzeptiert werden. */
const ALLOWED_CONTENT_TYPES = new Set([
  "image/png",
  "image/jpeg",
  "image/webp",
  "image/svg+xml",
  "image/x-icon",
  "image/vnd.microsoft.icon",
]);

const EXTENSION_BY_TYPE = {
  "image/png": "png",
  "image/jpeg": "jpg",
  "image/webp": "webp",
  "image/svg+xml": "svg",
  "image/x-icon": "ico",
  "image/vnd.microsoft.icon": "ico",
};

/** Größte Kantenlänge aus einem sizes-Attribut wie "192x192 512x512". */
const largestSize = (sizes) => {
  if (!sizes) return 0;
  const numbers = String(sizes)
    .split(/\s+/)
    .map((entry) => parseInt(entry.split(/[xX]/)[0], 10))
    .filter((value) => Number.isFinite(value));
  return numbers.length > 0 ? Math.max(...numbers) : 0;
};

/**
 * Liest Icon-Verweise aus dem HTML.
 *
 * Bewusst über einen Ausdruck statt über einen HTML-Parser: Gebraucht werden nur
 * link-Elemente im Kopfbereich, und eine zusätzliche Abhängigkeit im Backend
 * wäre dafür unverhältnismäßig. Fehlerhaft verschachteltes Markup kann dabei
 * übersehen werden; in dem Fall greift der Rückfall auf /favicon.ico.
 */
const parseIconLinks = (html) => {
  const links = [];
  const linkPattern = /<link\b[^>]*>/gi;
  const matches = html.match(linkPattern) || [];

  for (const tag of matches) {
    const rel = (tag.match(/\brel\s*=\s*["']([^"']+)["']/i) || [])[1];
    const href = (tag.match(/\bhref\s*=\s*["']([^"']+)["']/i) || [])[1];
    if (!rel || !href) continue;

    const relValue = rel.toLowerCase().trim();
    if (!REL_PRIORITY.includes(relValue)) continue;

    const sizes = (tag.match(/\bsizes\s*=\s*["']([^"']+)["']/i) || [])[1];
    links.push({
      rel: relValue,
      href,
      size: largestSize(sizes),
      priority: REL_PRIORITY.indexOf(relValue),
    });
  }

  // Größere Icons zuerst, bei Gleichstand die höher priorisierte Deklaration.
  return links.sort((a, b) => (b.size - a.size) || (a.priority - b.priority));
};

/** Verweis auf das Web-Manifest, falls vorhanden. */
const parseManifestHref = (html) => {
  const matches = html.match(/<link\b[^>]*>/gi) || [];
  for (const tag of matches) {
    const rel = (tag.match(/\brel\s*=\s*["']([^"']+)["']/i) || [])[1];
    if (!rel || rel.toLowerCase().trim() !== "manifest") continue;
    return (tag.match(/\bhref\s*=\s*["']([^"']+)["']/i) || [])[1] || null;
  }
  return null;
};

/** Icon-Einträge aus einem Web-Manifest, größte zuerst. */
const parseManifestIcons = (manifest) => {
  const icons = Array.isArray(manifest?.icons) ? manifest.icons : [];
  return icons
    .filter((icon) => icon?.src)
    .map((icon) => ({ href: icon.src, size: largestSize(icon.sizes), priority: 0 }))
    .sort((a, b) => b.size - a.size);
};

/** Macht einen möglicherweise relativen Verweis absolut. */
const toAbsoluteUrl = (href, baseUrl) => {
  try {
    return new URL(href, baseUrl).toString();
  } catch {
    return null;
  }
};

/** Inhaltshash, über den eine Änderung erkannt wird. */
const hashBuffer = (buffer) => crypto.createHash("sha256").update(buffer).digest("hex");

const extensionForContentType = (contentType) => {
  const base = String(contentType || "").split(";")[0].trim().toLowerCase();
  return EXTENSION_BY_TYPE[base] || null;
};

const isAllowedContentType = (contentType) => {
  const base = String(contentType || "").split(";")[0].trim().toLowerCase();
  return ALLOWED_CONTENT_TYPES.has(base);
};

/**
 * Stellt die Reihenfolge der Kandidaten zusammen: erst Manifest-Icons, dann
 * link-Elemente, zuletzt der Standardpfad /favicon.ico.
 */
const buildCandidateList = ({ html, manifest, pageUrl, manifestUrl }) => {
  const candidates = [];

  for (const icon of parseManifestIcons(manifest)) {
    const absolute = toAbsoluteUrl(icon.href, manifestUrl || pageUrl);
    if (absolute) candidates.push(absolute);
  }
  for (const link of parseIconLinks(html || "")) {
    const absolute = toAbsoluteUrl(link.href, pageUrl);
    if (absolute) candidates.push(absolute);
  }
  const fallback = toAbsoluteUrl("/favicon.ico", pageUrl);
  if (fallback) candidates.push(fallback);

  return [...new Set(candidates)];
};

module.exports = {
  ALLOWED_CONTENT_TYPES,
  buildCandidateList,
  extensionForContentType,
  hashBuffer,
  isAllowedContentType,
  largestSize,
  parseIconLinks,
  parseManifestHref,
  parseManifestIcons,
  toAbsoluteUrl,
};
