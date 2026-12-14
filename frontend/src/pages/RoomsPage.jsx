import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  Alert, Button, CircularProgress, Table, TableBody, TableCell, TableContainer,
  TableHead, TableRow, TextField, Stack,
} from '@mui/material';
import { apiRequest } from '../api.js';
import { period } from '../booking.js';

export default function RoomsPage() {
  const [rooms, setRooms] = useState([]);
  const [name, setName] = useState('');
  const [minCapacity, setMinCapacity] = useState('');
  const [startAt, setStartAt] = useState('');
  const [endAt, setEndAt] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    const controller = new AbortController();
    const { signal } = controller;
    async function search() {
      setLoading(true);
      setRooms([]);
      setError('');
      try {
        const params = new URLSearchParams();
        if (name.trim()) params.set('name', name.trim());
        if (minCapacity) {
          if (!Number.isInteger(Number(minCapacity)) || Number(minCapacity) < 1) {
            throw new Error('La capacité doit être un entier positif.');
          }
          params.set('minCapacity', minCapacity);
        }
        const byTime = startAt || endAt;
        if (byTime) {
          const slot = period(startAt, endAt);
          params.set('startAt', slot.startAt);
          params.set('endAt', slot.endAt);
        }
        const path = byTime ? '/api/rooms/available' : '/api/rooms';
        const data = await apiRequest(path + '?' + params, { signal });
        if (!signal.aborted) setRooms(data);
      } catch (err) {
        if (!signal.aborted) setError(err.message);
      } finally {
        if (!signal.aborted) setLoading(false);
      }
    }
    search();
    return () => controller.abort();
  }, [name, minCapacity, startAt, endAt]);

  return (
    <section className="page-section">
      <div className="page-heading">
        <div>
          <span className="section-eyebrow">Catalogue du campus</span>
          <h2>Salles</h2>
          <p>Indiquez un créneau en heure de Casablanca pour voir uniquement les salles libres.</p>
        </div>
      </div>
      <Stack direction={{ xs: 'column', md: 'row' }} spacing={2} className="filter-bar">
        <TextField label="Nom" size="small" value={name} onChange={e => setName(e.target.value)} />
        <TextField label="Capacité min." size="small" type="number" value={minCapacity}
          onChange={e => setMinCapacity(e.target.value)} slotProps={{ htmlInput: { min: 1 } }} />
        <TextField label="Début" size="small" type="datetime-local" value={startAt}
          onChange={e => setStartAt(e.target.value)} slotProps={{ inputLabel: { shrink: true } }} />
        <TextField label="Fin" size="small" type="datetime-local" value={endAt}
          onChange={e => setEndAt(e.target.value)} slotProps={{ inputLabel: { shrink: true } }} />
        <Button onClick={() => { setName(''); setMinCapacity(''); setStartAt(''); setEndAt(''); }}>
          Effacer
        </Button>
      </Stack>
      {loading && <CircularProgress size={24} />}
      {error && <Alert severity="info">{error}</Alert>}
      {!loading && !error && rooms.length === 0 && <Alert severity="info">Aucune salle ne correspond.</Alert>}
      {rooms.length > 0 && (
        <TableContainer>
          <Table size="small" className="data-table">
            <TableHead>
              <TableRow>
                <TableCell>Salle</TableCell><TableCell>Capacité</TableCell>
                <TableCell>Lieu</TableCell><TableCell align="right">Action</TableCell>
              </TableRow>
            </TableHead>
            <TableBody>{rooms.map(room => (
              <TableRow key={room.id}>
                <TableCell>{room.name}</TableCell><TableCell>{room.capacity}</TableCell>
                <TableCell>{room.location}</TableCell>
                <TableCell align="right">
                  <Button component={Link} to="../reservations" state={{ roomId: room.id, startAt, endAt }}>
                    Réserver
                  </Button>
                </TableCell>
              </TableRow>
            ))}</TableBody>
          </Table>
        </TableContainer>
      )}
    </section>
  );
}
