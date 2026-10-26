import { useEffect, useState } from 'react';
import { Alert, CircularProgress, Table, TableBody, TableCell, TableHead, TableRow, TextField, Stack } from '@mui/material';

const API = import.meta.env.VITE_API_URL || 'http://localhost:8081';

export default function RoomsPage() {
  const [rooms, setRooms] = useState([]);
  const [name, setName] = useState('');
  const [minCapacity, setMinCapacity] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    const params = new URLSearchParams();
    if (name.trim()) params.set('name', name.trim());
    if (minCapacity) params.set('minCapacity', minCapacity);
    setLoading(true);
    fetch(`${API}/api/rooms?${params}`, {
      headers: { Authorization: `Bearer ${localStorage.getItem('token')}` },
    })
      .then(r => { if (!r.ok) throw new Error(r.status === 401 ? 'Session expirée' : 'Chargement impossible'); return r.json(); })
      .then(data => { setRooms(data); setError(''); })
      .catch(e => setError(e.message))
      .finally(() => setLoading(false));
  }, [name, minCapacity]);

  return (
    <section>
      <h2>Salles</h2>
      <Stack direction="row" spacing={2} sx={{ mb: 2 }}>
        <TextField label="Nom" size="small" value={name} onChange={e => setName(e.target.value)} />
        <TextField label="Capacité min." size="small" type="number" value={minCapacity}
                   onChange={e => setMinCapacity(e.target.value)} />
      </Stack>
      {loading && <CircularProgress size={24} />}
      {error && <Alert severity="error">{error}</Alert>}
      {!loading && !error && rooms.length === 0 && <Alert severity="info">Aucune salle ne correspond.</Alert>}
      {rooms.length > 0 && (
        <Table size="small">
          <TableHead><TableRow><TableCell>Salle</TableCell><TableCell>Capacité</TableCell><TableCell>Lieu</TableCell></TableRow></TableHead>
          <TableBody>{rooms.map(r => (
            <TableRow key={r.id}><TableCell>{r.name}</TableCell><TableCell>{r.capacity}</TableCell><TableCell>{r.location}</TableCell></TableRow>
          ))}</TableBody>
        </Table>
      )}
    </section>
  );
}