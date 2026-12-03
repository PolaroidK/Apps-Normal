import React from 'react';
import { Routes, Route, Navigate } from 'react-router-dom';
import Layout from './components/Layout';
import Login from './pages/Login';
import Apps from './pages/Apps';
import WebApps from './pages/WebApps';
import WindowsApps from './pages/WindowsApps';
import AppAreas from './pages/AppAreas';
import Invitations from './pages/Invitations';
import InvitationAccept from './pages/InvitationAccept';
import Users from './pages/Users';
import Ratings from './pages/Ratings';
import Legal from './pages/Legal';
import Maintenance from './pages/Maintenance';
import { AuthProvider, useAuth } from './context/AuthContext';

const ProtectedRoute = ({ children, allowedRoles = ['admin'] }) => {
  const { currentUser, role, loading } = useAuth();
  // Solange die Sitzung nicht aufgelöst ist, wird nicht auf den Login geleitet.
  // Der AuthProvider zeigt in dieser Zeit ohnehin den Splash; die Prüfung hier
  // ist die zweite Absicherung gegen ein kurzes Aufblitzen des Login-Screens.
  if (loading) return null;
  if (!currentUser || !allowedRoles.includes(role)) {
    return <Navigate to="/login" replace />;
  }
  return children;
};

const CatalogEntry = () => {
  const { isAdmin } = useAuth();
  return <Navigate to={isAdmin ? "/apps" : "/windows-apps"} replace />;
};

function App({ colorMode, onColorModeChange }) {
  return (
    <AuthProvider>
      <Routes>
        <Route path="/login" element={<Login />} />
        <Route path="/impressum" element={<Legal page="/impressum" />} />
        <Route path="/datenschutz" element={<Legal page="/datenschutz" />} />
        {/* Öffentlich: Wer hier landet, hat noch kein Konto. Die Berechtigung
            ergibt sich aus dem Token im Link, geprüft von der Cloud Function. */}
        <Route path="/einladung/:invitationId" element={<InvitationAccept />} />
        <Route
          path="/"
          element={
            <ProtectedRoute allowedRoles={['admin', 'user']}>
              <Layout colorMode={colorMode} onColorModeChange={onColorModeChange} />
            </ProtectedRoute>
          }
        >
          <Route index element={<CatalogEntry />} />
          <Route path="apps" element={<ProtectedRoute><Apps colorMode={colorMode} onColorModeChange={onColorModeChange} /></ProtectedRoute>} />
          <Route path="web-apps" element={<ProtectedRoute><WebApps /></ProtectedRoute>} />
          <Route path="windows-apps" element={<WindowsApps />} />
          <Route path="bereiche" element={<ProtectedRoute allowedRoles={['admin']}><AppAreas /></ProtectedRoute>} />
          <Route path="windows-bereiche" element={<ProtectedRoute><AppAreas kind="windows" /></ProtectedRoute>} />
          <Route path="einladungen" element={<ProtectedRoute allowedRoles={['admin']}><Invitations /></ProtectedRoute>} />
          <Route path="ratings" element={<ProtectedRoute allowedRoles={['admin']}><Ratings /></ProtectedRoute>} />
          <Route path="users" element={<ProtectedRoute allowedRoles={['admin']}><Users /></ProtectedRoute>} />
          <Route path="wartung" element={<ProtectedRoute allowedRoles={['admin']}><Maintenance /></ProtectedRoute>} />
          <Route path="settings" element={<CatalogEntry />} />
        </Route>
      </Routes>
    </AuthProvider>
  );
}

export default App;
