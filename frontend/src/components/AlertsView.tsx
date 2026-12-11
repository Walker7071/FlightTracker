import { useState } from 'react';
import { formatDate, formatPrice, timeAgo } from '../lib/format';
import type { Alert } from '../lib/types';

interface Props {
  alerts: Alert[];
  loading: boolean;
  onOpen: (alert: Alert) => void;
  onToggle: (alert: Alert) => void;
  onDelete: (alert: Alert) => void;
  onChangeLimit: (alert: Alert, maxPrice: number) => Promise<void>;
}

function AlertRow({ alert, onOpen, onToggle, onDelete, onChangeLimit }: Omit<Props, 'alerts' | 'loading'> & { alert: Alert }) {
  const [editing, setEditing] = useState(false);
  const [value, setValue] = useState(String(Math.round(alert.maxPrice)));
  const reached = alert.currentPrice !== null && alert.currentPrice <= alert.maxPrice;
  const progress = alert.currentPrice === null ? 0 : Math.min(100, Math.round((alert.maxPrice / alert.currentPrice) * 100));
  const gap = alert.currentPrice === null ? null : alert.currentPrice - alert.maxPrice;

  const save = async () => {
    const amount = Number(value);
    if (Number.isFinite(amount) && amount >= 1) {
      await onChangeLimit(alert, amount);
      setEditing(false);
    }
  };

  return (
    <li className={`card alert-row ${alert.active ? '' : 'paused'} ${reached ? 'reached' : ''}`}>
      <div className="alert-top">
        <button className="route-link" onClick={() => onOpen(alert)} title="Open price chart">
          <strong>
            {alert.origin} <span className="arrow">→</span> {alert.destination}
          </strong>
          <small>{formatDate(alert.departureDate)}</small>
        </button>
        <span className={`pill ${reached ? 'ok' : alert.active ? 'info' : 'off'}`}>
          {reached ? 'Below your limit' : alert.active ? 'Watching' : 'Paused'}
        </span>
      </div>

      <div className="alert-prices">
        <div>
          <span className="label">Now</span>
          <strong>{alert.currentPrice === null ? '–' : formatPrice(alert.currentPrice, alert.currency)}</strong>
        </div>
        <div>
          <span className="label">Your limit</span>
          {editing ? (
            <span className="inline-edit">
              <input type="number" min={1} value={value} onChange={(e) => setValue(e.target.value)} aria-label="New price limit" />
              <button className="btn small primary" onClick={save}>Save</button>
              <button className="btn small ghost" onClick={() => setEditing(false)}>Cancel</button>
            </span>
          ) : (
            <strong>{formatPrice(alert.maxPrice, alert.currency)}</strong>
          )}
        </div>
        <div>
          <span className="label">{reached ? 'Under by' : 'To go'}</span>
          <strong>{gap === null ? '–' : formatPrice(Math.abs(gap), alert.currency)}</strong>
        </div>
      </div>

      <div className="meter" aria-hidden="true">
        <span style={{ width: `${progress}%` }} />
      </div>

      <div className="alert-actions">
        <small className="muted">
          {alert.lastNotifiedAt ? `Last notified ${timeAgo(alert.lastNotifiedAt)}` : 'Not triggered yet'}
        </small>
        <span>
          {!editing && <button className="link" onClick={() => setEditing(true)}>Edit limit</button>}
          <button className="link" onClick={() => onToggle(alert)}>{alert.active ? 'Pause' : 'Resume'}</button>
          <button className="link danger" onClick={() => onDelete(alert)}>Delete</button>
        </span>
      </div>
    </li>
  );
}

export default function AlertsView({ alerts, loading, ...handlers }: Props) {
  if (loading && alerts.length === 0) return <div className="empty">Loading your alerts…</div>;
  if (alerts.length === 0) {
    return (
      <div className="card empty big">
        <h3>No alerts yet</h3>
        <p>Search a route, set a price limit and we will notify you when the fare reaches it.</p>
      </div>
    );
  }
  return (
    <ul className="alert-list">
      {alerts.map((alert) => (
        <AlertRow key={alert.id} alert={alert} {...handlers} />
      ))}
    </ul>
  );
}
