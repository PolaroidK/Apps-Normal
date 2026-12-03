/** Wie `String.smartNorm()` in `util/TextExtensions.kt`. */
export function smartNorm(text: string): string {
  return text
    .toLowerCase()
    .replaceAll('ü', 'ue')
    .replaceAll('ä', 'ae')
    .replaceAll('ö', 'oe')
    .replaceAll('ß', 'ss')
    .replace(/[^\p{L}\p{N}]/gu, '');
}
