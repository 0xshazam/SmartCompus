import { useEffect, useState } from 'react';
import { Alert, CircularProgress, Table, TableBody, TableCell, TableHead, TableRow, TextField, Stack } from '@mui/material';

import { API_BASE_URL } from '../api';

export default function RoomsPage() {
  const [rooms, setRooms] = useState([]);
  const [name, setName] = useState('');
  const [minCapacity, setMinCapacity] = useState('');
  const [startAt, setStartAt] = useState('');
  const [endAt, setEndAt] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const periodMode = Boolean(startAt && endAt);

  useEffect(() => {
    if (periodMode && new Date(startAt) >= new Date(endAt)) {
      setError('La date de début doit être avant la date de fin');
      setRooms([]);
      setLoading(false);
      return;
    }

    setLoading(true);
    const request = periodMode
      ? fetch(`${API_BASE_URL}/api/rooms/available?${new URLSearchParams({
          startAt: new Date(startAt).toISOString(),
          endAt: new Date(endAt).toISOString(),
        })}`, { headers: { Authorization: `Bearer ${localStorage.getItem('token')}` } })
      : fetch(`${API_BASE_URL}/api/rooms?${(() => {
          const params = new URLSearchParams();
          if (name.trim()) params.set('name', name.trim());
          if (minCapacity) params.set('minCapacity', minCapacity);
          return params;
        })()}`, { headers: { Authorization: `Bearer ${localStorage.getItem('token')}` } });

    request
      .then(r => { if (!r.ok) throw new Error(r.status === 401 ? 'Session expirée' : 'Chargement impossible'); return r.json(); })
      .then(data => { setRooms(data); setError(''); })
      .catch(e => setError(e.message))
      .finally(() => setLoading(false));
  }, [name, minCapacity, startAt, endAt, periodMode]);

  return (
    <section className="page-section">
      <div className="page-heading">
        <div>
          <span className="section-eyebrow">Catalogue du campus</span>
          <h2>Salles</h2>
          <p>Recherchez une salle par nom, capacité ou disponibilité.</p>
        </div>
      </div>
      <Stack direction={{ xs: 'column', md: 'row' }} spacing={2} className="filter-bar">
        <TextField label="Nom" size="small" value={name} onChange={e => setName(e.target.value)}
                   disabled={periodMode} />
        <TextField label="Capacité min." size="small" type="number" value={minCapacity}
                   onChange={e => setMinCapacity(e.target.value)} disabled={periodMode} />
      </Stack>
      <Stack direction={{ xs: 'column', md: 'row' }} spacing={2} className="filter-bar" alignItems="center">
        <TextField label="Disponible à partir de" size="small" type="datetime-local"
                   value={startAt} onChange={e => setStartAt(e.target.value)}
                   slotProps={{ inputLabel: { shrink: true } }} />
        <TextField label="Jusqu'à" size="small" type="datetime-local"
                   value={endAt} onChange={e => setEndAt(e.target.value)}
                   slotProps={{ inputLabel: { shrink: true } }} />
      </Stack>
      {periodMode && (
        <Alert severity="info" sx={{ mb: 2 }}>
          Filtre par créneau actif : salles sans réservation active sur cette période (les filtres Nom/Capacité sont ignorés).
        </Alert>
      )}
      {loading && <CircularProgress size={24} />}
      {error && <Alert severity="error">{error}</Alert>}
      {!loading && !error && rooms.length === 0 && <Alert severity="info">Aucune salle ne correspond.</Alert>}
      {rooms.length > 0 && (
        <Table size="small" className="data-table">
          <TableHead><TableRow><TableCell>Salle</TableCell><TableCell>Capacité</TableCell><TableCell>Lieu</TableCell></TableRow></TableHead>
          <TableBody>{rooms.map(r => (
            <TableRow key={r.id}><TableCell>{r.name}</TableCell><TableCell>{r.capacity}</TableCell><TableCell>{r.location}</TableCell></TableRow>
          ))}</TableBody>
        </Table>
      )}
    </section>
  );
}
