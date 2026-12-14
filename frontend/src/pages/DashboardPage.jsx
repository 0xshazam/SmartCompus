import { useEffect, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  Alert,
  Box,
  Button,
  CircularProgress,
  Grid,
  Paper,
  Stack,
  Typography,
} from '@mui/material';
import {
  ArrowForwardRounded,
  EventAvailableRounded,
  GroupsRounded,
  MeetingRoomRounded,
  PersonRounded,
  SchoolRounded,
} from '@mui/icons-material';
import { apiRequest } from '../api.js';

const roleLabels = {
  student: 'étudiant',
  professor: 'professeur',
  admin: 'administrateur',
};

export default function DashboardPage({ user, role }) {
  const [summary, setSummary] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    const controller = new AbortController();
    apiRequest('/api/dashboard', { signal: controller.signal })
      .then(data => {
        setSummary(data);
        setError('');
      })
      .catch(requestError => {
        if (requestError.name !== 'AbortError') setError(requestError.message);
      });
    return () => controller.abort();
  }, []);

  const metrics = useMemo(() => {
    if (!summary) return [];
    const items = [
      {
        label: 'Salles actives',
        value: summary.roomCount,
        detail: 'disponibles dans le catalogue',
        icon: <MeetingRoomRounded />,
        tone: 'blue',
      },
      {
        label: 'Mes réservations',
        value: summary.reservationCount,
        detail: 'tous statuts confondus',
        icon: <EventAvailableRounded />,
        tone: 'cyan',
      },
    ];

    if (role === 'admin') {
      items.push(
        {
          label: 'Étudiants',
          value: summary.studentCount,
          detail: 'comptes enregistrés',
          icon: <GroupsRounded />,
          tone: 'indigo',
        },
        {
          label: 'Professeurs',
          value: summary.professorCount,
          detail: 'comptes enregistrés',
          icon: <SchoolRounded />,
          tone: 'teal',
        },
      );
    }
    return items;
  }, [summary, role]);

  return (
    <main>
      <section className="dashboard-hero">
        <div>
          <span className="section-eyebrow">Espace {roleLabels[role]}</span>
          <Typography variant="h3" component="h1">Bonjour, {user.name}</Typography>
          <Typography>
            Retrouvez l’essentiel du campus et gérez vos réservations en quelques étapes.
          </Typography>
        </div>
        <div className="hero-emblem" aria-hidden="true"><PersonRounded /></div>
      </section>

      {error && <Alert severity="error" sx={{ mb: 3 }}>{error}</Alert>}

      {!summary && !error ? (
        <Box className="dashboard-loading"><CircularProgress /><span>Chargement du tableau de bord…</span></Box>
      ) : (
        <Grid container spacing={2.5} className="metric-grid">
          {metrics.map(metric => (
            <Grid item xs={12} sm={6} md={role === 'admin' ? 3 : 6} key={metric.label}>
              <Paper className={`metric-card metric-${metric.tone}`} elevation={0}>
                <div className="metric-icon">{metric.icon}</div>
                <div>
                  <Typography className="metric-value">{metric.value}</Typography>
                  <Typography className="metric-label">{metric.label}</Typography>
                  <Typography className="metric-detail">{metric.detail}</Typography>
                </div>
              </Paper>
            </Grid>
          ))}
        </Grid>
      )}

      {role === 'admin' && summary && (
        <Alert severity={summary.pendingCount ? 'warning' : 'info'} sx={{ mb: 3 }}
          action={<Button component={Link} to="/admin/requests" color="inherit">Examiner</Button>}>
          Demandes à traiter · {summary.pendingCount}
        </Alert>
      )}

      <section className="quick-actions">
        <div className="section-heading">
          <div>
            <span className="section-eyebrow">Accès rapide</span>
            <Typography variant="h5" component="h2">Que souhaitez-vous faire ?</Typography>
          </div>
        </div>
        <Stack direction={{ xs: 'column', md: 'row' }} spacing={2}>
          <Paper className="action-card" elevation={0}>
            <div className="action-icon"><MeetingRoomRounded /></div>
            <div>
              <Typography variant="h6">Trouver une salle</Typography>
              <Typography>Consultez le catalogue ou recherchez les salles libres pour un créneau.</Typography>
            </div>
            <Button component={Link} to={`/${role}/rooms`} endIcon={<ArrowForwardRounded />}>
              Voir les salles
            </Button>
          </Paper>
          <Paper className="action-card" elevation={0}>
            <div className="action-icon"><EventAvailableRounded /></div>
            <div>
              <Typography variant="h6">Gérer mes réservations</Typography>
              <Typography>Créez une réservation et retrouvez l’historique de vos demandes.</Typography>
            </div>
            <Button component={Link} to={`/${role}/reservations`} endIcon={<ArrowForwardRounded />}>
              Mes réservations
            </Button>
          </Paper>
        </Stack>
      </section>
    </main>
  );
}
