import { useEffect, useMemo, useState } from 'react';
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
  TableBody,
  TableCell,
  TableHead,
  TableRow,
  TextField,
} from '@mui/material';
import { apiRequest } from '../api.js';

const casablancaDateTime = new Intl.DateTimeFormat('fr-MA', {
  dateStyle: 'medium',
  timeStyle: 'short',
  timeZone: 'Africa/Casablanca',
});

export default function ReservationsPage() {
  const [rooms, setRooms] = useState([]);
  const [reservations, setReservations] = useState([]);
  const [roomId, setRoomId] = useState('');
  const [startAt, setStartAt] = useState('');
  const [endAt, setEndAt] = useState('');
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [reservationToCancel, setReservationToCancel] = useState(null);
  const [cancellingId, setCancellingId] = useState(null);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');

  const roomNames = useMemo(
    () => new Map(rooms.map(room => [room.id, room.name])),
    [rooms],
  );

  useEffect(() => {
    const controller = new AbortController();
    Promise.all([
      apiRequest('/api/rooms', { signal: controller.signal }),
      apiRequest('/api/reservations/mine', { signal: controller.signal }),
    ])
      .then(([roomData, reservationData]) => {
        setRooms(roomData);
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
  }, []);

  async function handleSubmit(event) {
    event.preventDefault();
    setError('');
    setSuccess('');

    if (!roomId || !startAt || !endAt) {
      setError('La salle, le début et la fin sont obligatoires.');
      return;
    }

    const start = new Date(startAt);
    const end = new Date(endAt);
    if (Number.isNaN(start.getTime()) || Number.isNaN(end.getTime()) || start >= end) {
      setError('Le début doit être strictement antérieur à la fin.');
      return;
    }

    setSubmitting(true);
    try {
      await apiRequest('/api/reservations', {
        method: 'POST',
        body: JSON.stringify({
          roomId: Number(roomId),
          startAt: start.toISOString(),
          endAt: end.toISOString(),
        }),
      });
      const updated = await apiRequest('/api/reservations/mine');
      setReservations(updated);
      setStartAt('');
      setEndAt('');
      setSuccess('Réservation créée.');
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
      setReservationToCancel(null);
      setSuccess('Réservation annulée.');
    } catch (requestError) {
      setError(requestError.message);
    } finally {
      setCancellingId(null);
    }
  }

  return (
    <section className="page-section">
      <div className="page-heading">
        <div>
          <span className="section-eyebrow">Planning personnel</span>
          <h2>Mes réservations</h2>
          <p>Réservez une salle et suivez vos demandes depuis le même espace.</p>
        </div>
      </div>
      <form onSubmit={handleSubmit} className="reservation-form">
        <Stack direction={{ xs: 'column', md: 'row' }} spacing={2}>
          <FormControl size="small" sx={{ minWidth: 200 }}>
            <InputLabel id="reservation-room-label">Salle</InputLabel>
            <Select
              labelId="reservation-room-label"
              label="Salle"
              value={roomId}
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
          <Button type="submit" variant="contained" disabled={submitting || loading}>
            {submitting ? 'Réservation…' : 'Réserver'}
          </Button>
        </Stack>
      </form>

      {loading && <CircularProgress size={24} sx={{ mt: 2 }} />}
      {error && <Alert severity="error" sx={{ mt: 2 }}>{error}</Alert>}
      {success && <Alert severity="success" sx={{ mt: 2 }}>{success}</Alert>}
      {!loading && !error && reservations.length === 0 && (
        <Alert severity="info" sx={{ mt: 2 }}>Vous n'avez aucune réservation.</Alert>
      )}
      {reservations.length > 0 && (
        <Table size="small" sx={{ mt: 2 }} className="data-table">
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
            {reservations.map(reservation => (
              <TableRow key={reservation.id}>
                <TableCell>{roomNames.get(reservation.roomId) || `Salle #${reservation.roomId}`}</TableCell>
                <TableCell>{casablancaDateTime.format(new Date(reservation.startAt))}</TableCell>
                <TableCell>{casablancaDateTime.format(new Date(reservation.endAt))}</TableCell>
                <TableCell>
                  <Chip
                    label={reservation.status === 'ACTIVE' ? 'Active' : 'Annulée'}
                    color={reservation.status === 'ACTIVE' ? 'success' : 'default'}
                    size="small"
                  />
                </TableCell>
                <TableCell align="right">
                  {reservation.status === 'ACTIVE' && (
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
            ))}
          </TableBody>
        </Table>
      )}
      <Dialog
        open={reservationToCancel !== null}
        onClose={() => cancellingId === null && setReservationToCancel(null)}
      >
        <DialogTitle>Annuler cette réservation ?</DialogTitle>
        <DialogContent>
          <DialogContentText>
            La réservation de {reservationToCancel && (
              roomNames.get(reservationToCancel.roomId) || `la salle #${reservationToCancel.roomId}`
            )} sera conservée dans l'historique avec le statut « Annulée ».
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
