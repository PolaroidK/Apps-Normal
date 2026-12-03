import React, { createContext, useContext, useEffect, useState } from 'react';
import { auth, db } from '../firebase';
import { onAuthStateChanged, signInWithEmailAndPassword, signOut } from 'firebase/auth';
import { doc, getDoc, onSnapshot } from 'firebase/firestore';
import SplashScreen from '../components/SplashScreen';

const AuthContext = createContext();

export const useAuth = () => useContext(AuthContext);

/**
 * Zuletzt bestätigte Rolle je Konto.
 *
 * Sie dient ausschließlich dazu, die Oberfläche beim Neuladen sofort aufzubauen,
 * statt auf einen Firestore-Roundtrip zu warten. Sie ist keine
 * Sicherheitsentscheidung: Verbindlich sind die Firestore- und Storage-Regeln,
 * die serverseitig greifen. Ein manipulierter Eintrag verschafft niemandem
 * Zugriff, sondern höchstens eine Oberfläche, die anschließend leer bleibt.
 */
const ROLE_CACHE_KEY = 'solvexKnownRole';

const readCachedRole = (uid) => {
  try {
    const raw = localStorage.getItem(ROLE_CACHE_KEY);
    if (!raw) return null;
    const cached = JSON.parse(raw);
    return cached?.uid === uid ? cached.role : null;
  } catch {
    return null;
  }
};

const writeCachedRole = (uid, role) => {
  try {
    localStorage.setItem(ROLE_CACHE_KEY, JSON.stringify({ uid, role }));
  } catch {
    // Privater Modus oder voller Speicher: Der Cache ist optional.
  }
};

const clearCachedRole = () => {
  try {
    localStorage.removeItem(ROLE_CACHE_KEY);
  } catch {
    // Bewusst ignoriert, siehe oben.
  }
};

const isValidRole = (role) => role === 'admin' || role === 'user';

export const AuthProvider = ({ children }) => {
  const [currentUser, setCurrentUser] = useState(null);
  const [userProfile, setUserProfile] = useState(null);
  const [role, setRole] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  const resetAuthState = () => {
    setCurrentUser(null);
    setUserProfile(null);
    setRole(null);
  };

  /** Meldet ab und verwirft den Rollen-Cache. */
  const rejectUser = async (message) => {
    clearCachedRole();
    resetAuthState();
    setError(message);
    await signOut(auth);
  };

  /**
   * Liest die Rolle aus Firestore und übernimmt sie.
   *
   * Wirft nur bei einer echten Ablehnung. Ein Netzwerkfehler wird nach oben
   * gereicht und dort bewusst anders behandelt: Er darf keine Abmeldung
   * auslösen.
   */
  const applyAuthorizedUser = async (user) => {
    const userDoc = await getDoc(doc(db, 'users', user.uid));
    const userRole = userDoc.exists() ? userDoc.data().role : null;

    if (!isValidRole(userRole)) {
      await rejectUser('Zugriff verweigert: Nur registrierte Solvex-Konten können sich anmelden.');
      throw new Error('Zugriff verweigert');
    }

    setCurrentUser(user);
    setUserProfile(userDoc.data());
    setRole(userRole);
    setError(null);
    writeCachedRole(user.uid, userRole);
    return { user, role: userRole, profile: userDoc.data() };
  };

  useEffect(() => {
    const unsubscribe = onAuthStateChanged(auth, async (user) => {
      if (!user) {
        clearCachedRole();
        resetAuthState();
        setLoading(false);
        return;
      }

      // Ist die Rolle dieses Kontos bereits bekannt, wird die Oberfläche sofort
      // aufgebaut und die Prüfung läuft im Hintergrund weiter. Das vermeidet die
      // Wartezeit auf Firestore beim Öffnen und damit den kurzen Login-Screen.
      const cachedRole = readCachedRole(user.uid);
      if (isValidRole(cachedRole)) {
        setCurrentUser(user);
        setRole(cachedRole);
        setLoading(false);
      }

      try {
        await applyAuthorizedUser(user);
      } catch (err) {
        if (err?.message === 'Zugriff verweigert') {
          // Bereits behandelt: abgemeldet und Cache verworfen.
          console.warn('Konto ohne gültige Rolle abgewiesen.');
        } else {
          // Netzwerk- oder Regelfehler. Eine bestehende Sitzung bleibt bestehen;
          // ein Abmelden an dieser Stelle war die Ursache des Login-Screens beim
          // Öffnen. Ohne bekannten Cache bleibt nur die Fehlermeldung.
          console.error('Rollenprüfung fehlgeschlagen:', err);
          if (!isValidRole(cachedRole)) {
            setError('Die Rollenprüfung ist fehlgeschlagen. Bitte Verbindung prüfen.');
            resetAuthState();
          }
        }
      } finally {
        setLoading(false);
      }
    });

    return unsubscribe;
  }, []);

  // Neue Bereichsfreigaben und Entzüge aktualisieren den Katalog in derselben Sitzung.
  useEffect(() => {
    if (!currentUser?.uid) return undefined;
    return onSnapshot(doc(db, 'users', currentUser.uid), snapshot => {
      const profile = snapshot.data();
      if (!profile || !isValidRole(profile.role)) {
        rejectUser('Die Freischaltung für dieses Konto wurde entfernt.').catch(console.error);
        return;
      }
      setUserProfile(profile);
      setRole(profile.role);
      writeCachedRole(currentUser.uid, profile.role);
    }, () => setError('Die Kontofreigaben konnten nicht aktualisiert werden.'));
  }, [currentUser?.uid]);

  const login = async (email, password) => {
    setError(null);
    const credential = await signInWithEmailAndPassword(auth, email, password);
    return applyAuthorizedUser(credential.user);
  };

  const logout = async () => {
    clearCachedRole();
    return signOut(auth);
  };

  const value = {
    currentUser,
    userProfile,
    isAdmin: role === 'admin',
    isUser: role === 'user',
    // Bereiche, für die dieses Konto freigeschaltet ist. Die Abfrage auf `apps`
    // braucht sie, weil Firestore-Regeln nicht filtern und der Katalog deshalb
    // je Bereich einzeln gelesen wird. Der Wert stammt aus dem Nutzerdokument
    // beim Anmelden und wird über den Profil-Listener aktuell gehalten.
    areas: Array.isArray(userProfile?.areas) ? userProfile.areas : [],
    windowsAreas: Array.isArray(userProfile?.windowsAreas) ? userProfile.windowsAreas : [],
    role,
    loading,
    login,
    logout,
    error,
    setError,
  };

  return (
    <AuthContext.Provider value={value}>
      {loading ? <SplashScreen /> : children}
    </AuthContext.Provider>
  );
};
