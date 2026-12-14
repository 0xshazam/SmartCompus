import { test } from 'node:test';
import assert from 'node:assert/strict';
import { bookingState, period } from '../src/booking.js';

const day = (new Date().getFullYear() + 1) + '-08-10';

test('Une saisie correspond à l’heure du campus, quel que soit le fuseau du navigateur', () => {
  const slot = period(day + 'T09:15', day + 'T10:15');
  const local = new Intl.DateTimeFormat('fr-FR', { timeZone: 'Africa/Casablanca', timeStyle: 'short' });
  assert.equal(local.format(new Date(slot.startAt)), '09:15');
  assert.equal(local.format(new Date(slot.endAt)), '10:15');
});

test('Les créneaux incomplets, inversés ou passés sont refusés', () => {
  assert.throws(() => period(day + 'T09:00', ''));
  assert.throws(() => period(day + 'T10:00', day + 'T09:00'));
  assert.throws(() => period('2020-01-01T10:00', '2020-01-01T11:00'));
});

test('Le statut et les actions changent au début puis à la fin du créneau', () => {
  const startAt = day + 'T09:00:00Z';
  const endAt = day + 'T10:00:00Z';
  const at = (status, time) => bookingState({ status, startAt, endAt }, time);
  const start = Date.parse(startAt);
  for (const status of ['ACTIVE', 'PENDING']) {
    assert.ok(at(status, start - 1).cancellable);
    assert.ok(!at(status, start).cancellable);
  }
  for (const status of ['REJECTED', 'CANCELLED']) assert.ok(!at(status, start - 1).cancellable);
  assert.equal(at('PENDING', start).label, 'Expirée');
  assert.equal(at('ACTIVE', start).label, 'En cours');
  assert.equal(at('ACTIVE', Date.parse(endAt)).label, 'Terminée');
});
