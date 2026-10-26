import { useEffect, useMemo, useState } from 'react';
import {
  Alert,
  Button,
  Chip,
  CircularProgress,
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

  return (
    <section>
      <h2>Mes réservations</h2>
      <form onSubmit={handleSubmit}>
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
        <Table size="small" sx={{ mt: 2 }}>
          <TableHead>
            <TableRow>
              <TableCell>Salle</TableCell>
              <TableCell>Début</TableCell>
              <TableCell>Fin</TableCell>
              <TableCell>Statut</TableCell>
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
              </TableRow>
            ))}
          </TableBody>
        </Table>
      )}
    </section>
  );
}
