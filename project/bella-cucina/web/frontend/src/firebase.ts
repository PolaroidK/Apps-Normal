/**
 * Firebase-Anbindung der WebApp.
 *
 * Die Werte hier sind **nicht geheim**: ein Firebase-Web-Schlüssel identifiziert
 * nur das Projekt und steht in jeder ausgelieferten Web-App im Klartext. Der
 * Schutz der Daten kommt allein aus den Sicherheitsregeln (`firestore.rules`,
 * `storage.rules`) und der Anmeldung – nicht aus der Geheimhaltung dieser Werte.
 *
 * Der API-Schlüssel für die Rezepterkennung ist etwas völlig anderes: der liegt
 * ausschließlich im Worker und darf hier niemals auftauchen.
 */

import { initializeApp } from 'firebase/app';
import { getAuth } from 'firebase/auth';
import { getFirestore } from 'firebase/firestore';
import { getStorage } from 'firebase/storage';

const konfiguration = {
  apiKey: 'AIzaSyAh0aRcwATh7f427JpQ5fnMo7NehWnGgAw',
  authDomain: 'rezeptapp-37253.firebaseapp.com',
  projectId: 'rezeptapp-37253',
  storageBucket: 'rezeptapp-37253.firebasestorage.app',
  messagingSenderId: '141712072241',
  appId: '1:141712072241:web:c104f75235961ea8c7ff10',
};

const app = initializeApp(konfiguration);

export const auth = getAuth(app);
export const db = getFirestore(app);
export const storage = getStorage(app);
