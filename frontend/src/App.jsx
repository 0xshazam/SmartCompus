import { useState } from 'react';
import { BrowserRouter, Routes, Route, Navigate, Link } from 'react-router-dom';
import { ThemeProvider, createTheme, CssBaseline } from '@mui/material';
import Login from './pages/Login.jsx';
import RoomsPage from './pages/RoomsPage.jsx';
import ReservationsPage from './pages/ReservationsPage.jsx';
import { clearSession } from './api.js';

const theme = createTheme({ palette: { primary: { main: '#274b8b' } } });
function savedUser() {
  try {
    const user = JSON.parse(localStorage.getItem('user') || 'null');
    if (user && localStorage.getItem('token')) return user;
  } catch {
    // Invalid persisted data is handled like a logged-out session.
  }
  clearSession();
  return null;
}
export default function App() {
  const [user, setUser] = useState(savedUser);
  function onLogin(value) { setUser(value); localStorage.setItem('user', JSON.stringify(value)); }
  function onLogout() {
    clearSession();
    setUser(null);
  }
  function space(role) {
    if (!user) return <Navigate to="/login" replace />;
    if (user.role !== role) return <Navigate to={`/${user.role}`} replace />;
    return <main className="campus-shell">
      <header><strong>SmartCampus</strong><button onClick={onLogout}>Se déconnecter</button></header>
      <h1>Votre espace campus</h1><p>{user.email}</p>
      <p>Rôle : {user.role}</p>
      <nav>
        <Link to={`/${role}/rooms`}>Salles</Link>
        <Link to={`/${role}/reservations`}>Réservations</Link>
      </nav>
      <Routes>
        <Route index element={<p>Bienvenue.</p>} />
        <Route path="rooms" element={<RoomsPage />} />
        <Route path="reservations" element={<ReservationsPage />} />
      </Routes>
    </main>;
  }
  return <ThemeProvider theme={theme}><CssBaseline /><BrowserRouter><Routes>
    <Route path="/" element={<main className="campus-shell"><h1>SmartCampus</h1><p>Services du campus</p><Link to="/login">Se connecter</Link></main>} />
    <Route path="/login" element={user ? <Navigate to={`/${user.role}`} replace /> : <Login onLogin={onLogin} />} />
    {['student', 'professor', 'admin'].map(role => <Route key={role} path={`/${role}/*`} element={space(role)} />)}
    <Route path="*" element={<Navigate to="/" replace />} />
  </Routes></BrowserRouter></ThemeProvider>;
}
