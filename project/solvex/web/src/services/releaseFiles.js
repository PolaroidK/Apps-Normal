export const releaseFileKey = name => String(name || '').normalize('NFC').toLowerCase()
  .replace(/^\d{13}_/, '')
  .replace(/^[a-f0-9]{8}-[a-f0-9-]{27}_/, '')
  .replace(/(^|[_\s-])v?\d+(?:\.\d+)+(?:[-.]?(?:alpha|beta|rc)\d*)?(?=[_\s.-]|$)/gi, '$1{version}');
