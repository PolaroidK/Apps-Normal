/** Die bewusste E-Mail-Maskierung gilt auch in der Bereichsauswahl. */
export const maskEmail = (email = '') => {
  const [name = '', domain = ''] = email.split('@');
  if (!email || !domain) return 'E-Mail verborgen';
  const maskPart = (value, visibleStart = 2) => value.length <= visibleStart
    ? `${value.slice(0, 1)}***`
    : `${value.slice(0, visibleStart)}${'•'.repeat(Math.min(value.length - visibleStart, 7))}`;
  const domainParts = domain.split('.');
  const domainName = domainParts.shift() || '';
  const ending = domainParts.join('.');
  return `${maskPart(name)}@${maskPart(domainName, 1)}${ending ? `.${ending}` : ''}`;
};

export const adminUserLabel = (user) => user.adminName || maskEmail(user.email);
