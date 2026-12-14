import { useLocation } from 'react-router-dom';
import { useEffect, useState } from 'react';
import {
  Alert,
  Button,
  Chip,
  CircularProgress,
  Dialog,
  DialogActions,
  DialogContent,
  DialogContentText,
  DialogTitle,
  FormControl,
  InputLabel,
  MenuItem,
  Select,
  Stack,
  Table,
  TableContainer,
  TableBody,
  TableCell,
  TableHead,
  TableRow,
  TextField,
} from '@mui/material';
import { apiRequest } from '../api.js';
import { bookingState, formatDate, period } from '../booking.js';

export default function ReservationsPage({ role }) {
  const { state } = useLocation();
  const [rooms, setRooms] = useState([]);
  const [reservations, setReservations] = useState([]);
  const [roomId, setRoomId] = useState(state?.roomId ?? '');
  const [startAt, setStartAt] = useState(state?.startAt ?? '');
  const [endAt, setEndAt] = useState(state?.endAt ?? '');
  const [now, setNow] = useState(Date.now);
  const [refresh, setRefresh] = useState(0);
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [reservationToCancel, setReservationToCancel] = useState(null);
  const [cancellingId, setCancellingId] = useState(null);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');

  useEffect(() => {
    const timer = setInterval(() => setNow(Date.now()), 15000);
    return () => clearInterval(timer);
  }, []);

  useEffect(() => {
    setLoading(true);
    const controller = new AbortController();
    Promise.all([
      apiRequest('/api/rooms', { signal: controller.signal }),
      apiRequest('/api/reservations/mine', { signal: controller.signal }),
    ])
      .then(([roomData, reservationData]) => {
        if (controller.signal.aborted) return;
        setNow(Date.now());
        setRooms(roomData);
        setRoomId(id => roomData.some(room => room.id === id) ? id : '');
        setReservations(reservationData);
        setError('');
      })
      .catch(requestError => {
        if (requestError.name !== 'AbortError') setError(requestError.message);
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false);
      });
    return () => controller.abort();
  }, [refresh]);

  async function handleSubmit(event) {
    event.preventDefault();
    setError('');
    setSuccess('');

    if (!roomId || !startAt || !endAt) {
      setError('La salle, le début et la fin sont obligatoires.');
      return;
    }

    setSubmitting(true);
    try {
      const created = await apiRequest('/api/reservations', {
        method: 'POST',
        body: JSON.stringify({ roomId: Number(roomId), ...period(startAt, endAt) }),
      });
      setReservations(current => [...current, created].sort((a, b) => Date.parse(a.startAt) - Date.parse(b.startAt)));
      setStartAt('');
      setEndAt('');
      setSuccess(created.status === 'ACTIVE' ? 'Réservation confirmée.' : 'Demande envoyée à l’administration.');
    } catch (requestError) {
      setError(requestError.message);
    } finally {
      setSubmitting(false);
    }
  }

  async function handleCancel() {
    if (!reservationToCancel) return;

    setError('');
    setSuccess('');
    setCancellingId(reservationToCancel.id);
    try {
      const updated = await apiRequest(`/api/reservations/${reservationToCancel.id}/cancel`, {
        method: 'POST',
      });
      setReservations(current => current.map(reservation => (
        reservation.id === updated.id ? updated : reservation
      )));
      setSuccess('Réservation annulée.');
    } catch (requestError) {
      setError(requestError.message);
    } finally {
      setReservationToCancel(null);
      setCancellingId(null);
    }
  }

  return (
    <section className="page-section">
      <div className="page-heading">
        <div>
          <span className="section-eyebrow">Planning personnel</span>
          <h2>Mes réservations</h2>
          <p>Heure de Casablanca. {role === 'admin'
            ? 'Vos réservations sont confirmées immédiatement.'
            : 'Le créneau est bloqué en attendant la décision de l’administration.'}</p>
        </div>
      </div>
      <form onSubmit={handleSubmit} className="reservation-form">
        <Stack direction={{ xs: 'column', md: 'row' }} spacing={2}>
          <FormControl size="small" sx={{ minWidth: 200 }}>
            <InputLabel id="reservation-room-label">Salle</InputLabel>
            <Select
              labelId="reservation-room-label"
              label="Salle"
              value={rooms.length ? roomId : ''}
              onChange={event => setRoomId(event.target.value)}
            >
              {rooms.map(room => (
                <MenuItem key={room.id} value={room.id}>{room.name}</MenuItem>
              ))}
            </Select>
          </FormControl>
          <TextField
            label="Début"
            type="datetime-local"
            size="small"
            value={startAt}
            onChange={event => setStartAt(event.target.value)}
            slotProps={{ inputLabel: { shrink: true } }}
          />
          <TextField
            label="Fin"
            type="datetime-local"
            size="small"
            value={endAt}
            onChange={event => setEndAt(event.target.value)}
            slotProps={{ inputLabel: { shrink: true } }}
          />
          <Button type="submit" variant="contained" disabled={submitting || loading || !rooms.length}>
            {submitting ? 'Envoi…' : role === 'admin' ? 'Réserver' : 'Envoyer la demande'}
          </Button>
        </Stack>
      </form>

      <Button variant="outlined" disabled={loading || submitting || cancellingId !== null}
        onClick={() => { setSuccess(''); setRefresh(value => value + 1); }}>Actualiser</Button>
      {loading && <CircularProgress size={24} sx={{ mt: 2 }} />}
      {error && <Alert severity="error" sx={{ mt: 2 }}>{error}</Alert>}
      {success && <Alert severity="success" sx={{ mt: 2 }}>{success}</Alert>}
      {!loading && !error && reservations.length === 0 && (
        <Alert severity="info" sx={{ mt: 2 }}>Vous n'avez aucune réservation.</Alert>
      )}
      {!loading && reservations.length > 0 && (
        <TableContainer>
          <Table size="small" className="data-table">
            <TableHead>
              <TableRow>
                <TableCell>Salle</TableCell>
                <TableCell>Début</TableCell>
                <TableCell>Fin</TableCell>
                <TableCell>Statut</TableCell>
                <TableCell align="right">Action</TableCell>
              </TableRow>
            </TableHead>
            <TableBody>
              {reservations.map(reservation => {
                const status = bookingState(reservation, now);
                return (
                  <TableRow key={reservation.id}>
                    <TableCell>{reservation.roomName}</TableCell>
                    <TableCell>{formatDate(reservation.startAt)}</TableCell>
                    <TableCell>{formatDate(reservation.endAt)}</TableCell>
                    <TableCell>
                      <Chip label={status.label} color={status.color} size="small" />
                    </TableCell>
                    <TableCell align="right">
                      {status.cancellable && (
                        <Button
                          color="error"
                          size="small"
                          onClick={() => setReservationToCancel(reservation)}
                          disabled={cancellingId !== null}
                        >
                          Annuler
                        </Button>
                      )}
                    </TableCell>
                  </TableRow>
                );
              })}
            </TableBody>
          </Table>
        </TableContainer>
      )}
      <Dialog
        open={reservationToCancel !== null}
        onClose={() => cancellingId === null && setReservationToCancel(null)}
      >
        <DialogTitle>Annuler cette réservation ?</DialogTitle>
        <DialogContent>
          <DialogContentText>
            {reservationToCancel && reservationToCancel.roomName + ' · ' + formatDate(reservationToCancel.startAt)}
            <br />Le créneau sera libéré et la réservation restera dans votre historique.
          </DialogContentText>
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setReservationToCancel(null)} disabled={cancellingId !== null}>
            Garder
          </Button>
          <Button color="error" onClick={handleCancel} disabled={cancellingId !== null} autoFocus>
            {cancellingId ? 'Annulation…' : 'Confirmer l’annulation'}
          </Button>
        </DialogActions>
      </Dialog>
    </section>
  );
}
