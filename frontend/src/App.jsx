import { useState } from 'react';
import { BrowserRouter, Routes, Route, Navigate, NavLink, Link } from 'react-router-dom';
import {
  AppBar,
  Avatar,
  Box,
  Button,
  Chip,
  Container,
  CssBaseline,
  Stack,
  ThemeProvider,
  Toolbar,
  Typography,
  createTheme,
} from '@mui/material';
import {
  DashboardRounded,
  FactCheckRounded,
  EventNoteRounded,
  LogoutRounded,
  MeetingRoomRounded,
  SchoolRounded,
} from '@mui/icons-material';
import ApprovalsPage from './pages/ApprovalsPage.jsx';
import Login from './pages/Login.jsx';
import DashboardPage from './pages/DashboardPage.jsx';
import ReservationsPage from './pages/ReservationsPage.jsx';
import RoomsPage from './pages/RoomsPage.jsx';
import { clearSession } from './api.js';

const theme = createTheme({ palette: { primary: { main: '#274b8b' } } });

const roleLabels = {
  student: 'Étudiant',
  professor: 'Professeur',
  admin: 'Administrateur',
};

function savedUser() {
  try {
    const user = JSON.parse(sessionStorage.getItem('user') || 'null');
    if (user?.email && Object.hasOwn(roleLabels, user.role) && sessionStorage.getItem('token')) return user;
  } catch {
    // Invalid persisted data is handled like a logged-out session.
  }
  clearSession();
  return null;
}

function HomePage() {
  return (
    <main className="welcome-page">
      <div className="welcome-orb welcome-orb-top" />
      <div className="welcome-orb welcome-orb-bottom" />
      <section className="welcome-card">
        <div className="welcome-mark"><SchoolRounded /></div>
        <Typography variant="h2" component="h1">SmartCampus</Typography>
        <Typography className="welcome-copy">
          Consultez les salles du campus et organisez vos réservations depuis un seul espace.
        </Typography>
        <Button component={Link} to="/login" variant="contained" size="large">
          Accéder à mon espace
        </Button>
      </section>
    </main>
  );
}

function Workspace({ user, role, onLogout }) {
  const base = `/${role}`;
  const navigation = [
    { label: 'Tableau de bord', path: base, end: true, icon: <DashboardRounded /> },
    { label: 'Salles', path: `${base}/rooms`, icon: <MeetingRoomRounded /> },
    { label: 'Réservations', path: `${base}/reservations`, icon: <EventNoteRounded /> },
  ];
  if (role === 'admin') {
    navigation.push({ label: 'Demandes', path: base + '/requests', icon: <FactCheckRounded /> });
  }

  return (
    <Box className="workspace">
      <AppBar position="sticky" elevation={0} className="campus-navbar">
        <Toolbar className="navbar-toolbar">
          <NavLink to={base} end className="brand-link" aria-label="Accueil SmartCampus">
            <span className="brand-mark"><SchoolRounded /></span>
            <span>
              <strong>SmartCampus</strong>
              <small>Services du campus</small>
            </span>
          </NavLink>

          <Box component="nav" className="main-navigation" aria-label="Navigation principale">
            {navigation.map(item => (
              <Button
                key={item.path}
                component={NavLink}
                to={item.path}
                end={item.end}
                startIcon={item.icon}
                className="nav-button"
              >
                {item.label}
              </Button>
            ))}
          </Box>

          <Stack direction="row" spacing={1.25} alignItems="center" className="account-area">
            <Avatar className="user-avatar">{user.email.charAt(0).toUpperCase()}</Avatar>
            <Box className="account-copy">
              <Typography variant="body2">{user.email}</Typography>
              <Chip label={roleLabels[role]} size="small" />
            </Box>
            <Button
              color="inherit"
              onClick={onLogout}
              startIcon={<LogoutRounded />}
              className="logout-button"
            >
              Se déconnecter
            </Button>
          </Stack>
        </Toolbar>
      </AppBar>

      <Container maxWidth="lg" className="workspace-content">
        <Routes>
          <Route index element={<DashboardPage user={user} role={role} />} />
          <Route path="rooms" element={<RoomsPage />} />
          <Route path="reservations" element={<ReservationsPage role={role} />} />
          {role === 'admin' && <Route path="requests" element={<ApprovalsPage />} />}
          <Route path="*" element={<Navigate to={base} replace />} />
        </Routes>
      </Container>
    </Box>
  );
}

export default function App() {
  const [user, setUser] = useState(savedUser);

  function onLogin(value) {
    setUser(value);
    sessionStorage.setItem('user', JSON.stringify(value));
  }

  function onLogout() {
    clearSession();
    setUser(null);
  }

  function protectedSpace(role) {
    if (!user) return <Navigate to="/login" replace />;
    if (user.role !== role) return <Navigate to={`/${user.role}`} replace />;
    return <Workspace user={user} role={role} onLogout={onLogout} />;
  }

  return (
    <ThemeProvider theme={theme}>
      <CssBaseline />
      <BrowserRouter>
        <Routes>
          <Route path="/" element={<HomePage />} />
          <Route
            path="/login"
            element={user ? <Navigate to={`/${user.role}`} replace /> : <Login onLogin={onLogin} />}
          />
          {['student', 'professor', 'admin'].map(role => (
            <Route key={role} path={`/${role}/*`} element={protectedSpace(role)} />
          ))}
          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </BrowserRouter>
    </ThemeProvider>
  );
}
