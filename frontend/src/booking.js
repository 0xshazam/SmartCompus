const zone = 'Africa/Casablanca';
const clock = new Intl.DateTimeFormat('sv-SE', {
  timeZone: zone, dateStyle: 'short', timeStyle: 'short',
});
const display = new Intl.DateTimeFormat('fr-FR', {
  timeZone: zone, dateStyle: 'medium', timeStyle: 'short',
});

export function formatDate(instant) {
  return display.format(new Date(instant));
}

// Les champs datetime-local représentent l'heure du campus, même depuis un autre fuseau.
// Au Maroc, une heure locale peut correspondre à UTC ou UTC+1 selon la date.
function toInstant(value) {
  const utc = Date.parse(value + ':00Z');
  if (!Number.isFinite(utc)) throw new Error('Date invalide.');
  const matches = [utc, utc - 3600000].filter(time => clock.format(time).replace(' ', 'T') === value);
  if (matches.length !== 1) {
    throw new Error("Heure ambiguë ou inexistante à Casablanca. Choisissez une autre heure.");
  }
  return new Date(matches[0]);
}

export function period(startAt, endAt) {
  if (!startAt || !endAt) throw new Error('Indiquez le début et la fin du créneau.');
  const start = toInstant(startAt);
  const end = toInstant(endAt);
  if (start >= end) throw new Error('La fin doit suivre le début.');
  if (start.getTime() <= Date.now()) throw new Error('Choisissez un créneau à venir.');
  return { startAt: start.toISOString(), endAt: end.toISOString() };
}

export function bookingState(booking, now) {
  const started = Date.parse(booking.startAt) <= now;
  switch (booking.status) {
    case 'PENDING':
      return started ? { label: 'Expirée' } : { label: 'En attente', color: 'warning', cancellable: true };
    case 'ACTIVE':
      if (Date.parse(booking.endAt) <= now) return { label: 'Terminée' };
      return { label: started ? 'En cours' : 'Confirmée', color: 'success', cancellable: !started };
    case 'REJECTED': return { label: 'Refusée', color: 'error' };
    case 'CANCELLED': return { label: 'Annulée' };
    default: return { label: 'Statut inconnu' };
  }
}
