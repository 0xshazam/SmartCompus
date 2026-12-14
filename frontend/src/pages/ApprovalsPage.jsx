import { useEffect, useState } from 'react';
import {
  Alert, Button, CircularProgress, Dialog, DialogActions, DialogContent, DialogTitle,
  Stack, Table, TableBody, TableCell, TableContainer, TableHead, TableRow,
} from '@mui/material';
import { apiRequest } from '../api.js';
import { formatDate } from '../booking.js';

export default function ApprovalsPage() {
  const [requests, setRequests] = useState([]);
  const [decision, setDecision] = useState(null);
  const [feedback, setFeedback] = useState(null);
  const [busy, setBusy] = useState(false);
  const [loading, setLoading] = useState(true);
  const [refresh, setRefresh] = useState(0);
  const [now, setNow] = useState(Date.now);
  const [error, setError] = useState('');

  const upcoming = requests.filter(request => Date.parse(request.startAt) > now);

  useEffect(() => {
    const timer = setInterval(() => setNow(Date.now()), 15000);
    return () => clearInterval(timer);
  }, []);

  useEffect(() => {
    const controller = new AbortController();
    const { signal } = controller;
    setLoading(true);
    setError('');
    apiRequest('/api/admin/reservations/pending', { signal })
      .then(data => { if (!signal.aborted) setRequests(data); })
      .catch(err => { if (!signal.aborted) setError(err.message); })
      .finally(() => { if (!signal.aborted) setLoading(false); });
    return () => controller.abort();
  }, [refresh]);

  async function decide() {
    const { request, approve } = decision;
    setBusy(true);
    try {
      const action = approve ? 'approve' : 'reject';
      await apiRequest('/api/admin/reservations/' + request.id + '/' + action, { method: 'POST' });
      setFeedback({ type: 'success', text: approve ? 'Réservation confirmée.' : 'Demande refusée. Le créneau est libre.' });
    } catch (err) {
      setFeedback({ type: 'error', text: err.message });
    } finally {
      setDecision(null);
      setBusy(false);
      setRefresh(value => value + 1);
    }
  }

  return (
    <section className="page-section">
      <div className="page-heading">
        <span className="section-eyebrow">Administration</span>
        <h2>Demandes en attente</h2>
        <p>Les créneaux sont bloqués jusqu’à votre décision ou au début de la séance. Heure de Casablanca.</p>
      </div>
      <Button variant="outlined" disabled={loading || busy}
        onClick={() => { setFeedback(null); setRefresh(value => value + 1); }}>Actualiser</Button>
      {feedback && <Alert severity={feedback.type} sx={{ mt: 2 }}>{feedback.text}</Alert>}
      {loading && <CircularProgress size={22} sx={{ ml: 2 }} />}
      {error && <Alert severity="error" sx={{ mt: 2 }}>{error}</Alert>}
      {!loading && !error && (upcoming.length === 0 ? (
        <Alert severity="info" sx={{ mt: 2 }}>Aucune demande à traiter.</Alert>
      ) : (
        <TableContainer>
          <Table size="small" className="data-table">
            <TableHead>
              <TableRow>
                <TableCell>Salle</TableCell><TableCell>Demandeur</TableCell>
                <TableCell>Début</TableCell><TableCell>Fin</TableCell>
                <TableCell align="right">Décision</TableCell>
              </TableRow>
            </TableHead>
            <TableBody>
              {upcoming.map(request => (
                <TableRow key={request.id}>
                  <TableCell>{request.roomName}</TableCell>
                  <TableCell>{request.ownerEmail}</TableCell>
                  <TableCell>{formatDate(request.startAt)}</TableCell>
                  <TableCell>{formatDate(request.endAt)}</TableCell>
                  <TableCell>
                    <Stack direction="row" justifyContent="flex-end" spacing={1}>
                      <Button color="error" onClick={() => setDecision({ request, approve: false })}>Refuser</Button>
                      <Button variant="contained" onClick={() => setDecision({ request, approve: true })}>Approuver</Button>
                    </Stack>
                  </TableCell>
                </TableRow>
              ))}
            </TableBody>
          </Table>
        </TableContainer>
      ))}
      <Dialog open={Boolean(decision)} onClose={() => !busy && setDecision(null)}>
        <DialogTitle>{decision?.approve ? 'Approuver cette demande ?' : 'Refuser cette demande ?'}</DialogTitle>
        {decision && (
          <DialogContent>
            <strong>{decision.request.roomName}</strong> · {decision.request.ownerEmail}<br />
            {formatDate(decision.request.startAt)} – {formatDate(decision.request.endAt)}
          </DialogContent>
        )}
        <DialogActions>
          <Button disabled={busy} onClick={() => setDecision(null)}>Retour</Button>
          <Button variant="contained" color={decision?.approve ? 'primary' : 'error'}
            disabled={busy} onClick={decide}>Confirmer</Button>
        </DialogActions>
      </Dialog>
    </section>
  );
}
