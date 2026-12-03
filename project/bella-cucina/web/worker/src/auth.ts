/**
 * Prüfung des Firebase-ID-Tokens.
 *
 * Der Worker läuft nicht in Node, deshalb ist firebase-admin hier nicht
 * verwendbar. Stattdessen wird das ID-Token als JWT gegen Googles öffentliche
 * Schlüssel geprüft – das ist genau, was firebase-admin intern auch tut.
 */

import { createRemoteJWKSet, jwtVerify } from 'jose';

/** Googles JWK-Endpunkt für Firebase-ID-Tokens. Die Schlüssel rotieren regelmäßig. */
const JWKS = createRemoteJWKSet(
  new URL('https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com'),
);

export interface Aufrufer {
  uid: string;
  email?: string;
}

export class AuthFehler extends Error {}

/**
 * Prüft den `Authorization: Bearer <ID-Token>`-Header und gibt den Aufrufer zurück.
 *
 * @param projektId Die Firebase-Projekt-ID. Sie bestimmt Issuer und Audience;
 *   ohne diese Prüfung würde ein Token aus einem fremden Firebase-Projekt
 *   akzeptiert werden.
 */
export async function pruefeAufrufer(request: Request, projektId: string): Promise<Aufrufer> {
  const header = request.headers.get('Authorization');
  if (!header?.startsWith('Bearer ')) {
    throw new AuthFehler('Kein Bearer-Token im Authorization-Header.');
  }

  const token = header.slice('Bearer '.length).trim();
  if (!token) {
    throw new AuthFehler('Das Bearer-Token ist leer.');
  }

  try {
    const { payload } = await jwtVerify(token, JWKS, {
      issuer: `https://securetoken.google.com/${projektId}`,
      audience: projektId,
      algorithms: ['RS256'],
      requiredClaims: ['sub', 'iat', 'exp'],
    });

    // Firebase legt die uid in "sub" ab; "user_id" ist ein Alias.
    const uid = typeof payload.sub === 'string' ? payload.sub : undefined;
    if (!uid) {
      throw new AuthFehler('Das Token enthält keine Benutzerkennung.');
    }

    return {
      uid,
      email: typeof payload.email === 'string' ? payload.email : undefined,
    };
  } catch (fehler) {
    if (fehler instanceof AuthFehler) {
      throw fehler;
    }
    throw new AuthFehler(`Das Token ist ungültig oder abgelaufen: ${(fehler as Error).message}`);
  }
}

/**
 * Prüft, ob der Aufrufer importieren darf.
 *
 * Ein gültiges Firebase-Token bedeutet nur "irgendein Konto dieses Projekts".
 * Der Import kostet Geld pro Aufruf, deshalb wird zusätzlich gegen eine
 * ausdrückliche Liste erlaubter Konten geprüft.
 */
export function darfImportieren(aufrufer: Aufrufer, erlaubteUids: string): boolean {
  const erlaubt = erlaubteUids
    .split(',')
    .map((eintrag) => eintrag.trim())
    .filter(Boolean);

  // Eine leere Liste erlaubt niemanden. Das ist Absicht: eine fehlende
  // Konfiguration darf den Endpunkt nicht versehentlich für alle öffnen.
  return erlaubt.includes(aufrufer.uid);
}
