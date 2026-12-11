import { useState } from 'react';
import type { FormEvent } from 'react';
import { formatPrice } from '../lib/format';
import type { Alert } from '../lib/types';

interface Props {
  routeLabel: string;
  currency: string;
  bestPrice: number | null;
  low30d: number | null;
  existing: Alert | null;
  loggedIn: boolean;
  onRequireLogin: () => void;
  onCreate: (maxPrice: number) => Promise<void>;
}

export default function AlertCreator({ routeLabel, currency, bestPrice, low30d, existing, loggedIn, onRequireLogin, onCreate }: Props) {
  const [value, setValue] = useState('');
  const [busy, setBusy] = useState(false);

  const suggestions =
    bestPrice === null
      ? []
      : [
          { label: '−5%', amount: Math.floor(bestPrice * 0.95) },
          { label: '−10%', amount: Math.floor(bestPrice * 0.9) },
          { label: '−20%', amount: Math.floor(bestPrice * 0.8) },
          ...(low30d !== null && low30d < bestPrice ? [{ label: '30-day low', amount: Math.ceil(low30d) }] : []),
        ];

  const submit = async (event: FormEvent) => {
    event.preventDefault();
    if (!loggedIn) return onRequireLogin();
    const amount = Number(value);
    if (!Number.isFinite(amount) || amount < 1) return;
    setBusy(true);
    try {
      await onCreate(amount);
      setValue('');
    } finally {
      setBusy(false);
    }
  };

  return (
    <section className="card alert-creator">
      <h3>Price alert</h3>
      <p className="muted">
        Get notified when <strong>{routeLabel}</strong> drops to your limit or below.
      </p>

      {existing ? (
        <div className="existing">
          You already watch this flight at <strong>{formatPrice(existing.maxPrice, existing.currency)}</strong>
          {existing.active ? '.' : ' (paused).'} Manage it under “My alerts”.
        </div>
      ) : (
        <form onSubmit={submit}>
          <div className="input-group">
            <input
              type="number"
              inputMode="numeric"
              min={1}
              step={1}
              placeholder={bestPrice ? `e.g. ${Math.floor(bestPrice * 0.9)}` : 'Price limit'}
              value={value}
              onChange={(e) => setValue(e.target.value)}
              aria-label={`Price limit in ${currency}`}
            />
            <span className="suffix">{currency}</span>
          </div>
          {suggestions.length > 0 && (
            <div className="chips">
              {suggestions.map((s) => (
                <button type="button" key={s.label} className="chip" onClick={() => setValue(String(s.amount))}>
                  {s.label} · {formatPrice(s.amount, currency)}
                </button>
              ))}
            </div>
          )}
          <button className="btn primary wide" type="submit" disabled={busy || (loggedIn && !value)}>
            {loggedIn ? (busy ? 'Saving…' : 'Create alert') : 'Sign in to create an alert'}
          </button>
        </form>
      )}
    </section>
  );
}
