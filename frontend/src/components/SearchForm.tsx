import { useState } from 'react';
import type { FormEvent } from 'react';
import { todayPlus } from '../lib/format';
import type { Airport } from '../lib/types';
import AirportInput from './AirportInput';

interface Props {
  origin: Airport | null;
  destination: Airport | null;
  date: string;
  loading: boolean;
  onSubmit: (origin: Airport, destination: Airport, date: string) => void;
}

export default function SearchForm(props: Props) {
  const [origin, setOrigin] = useState<Airport | null>(props.origin);
  const [destination, setDestination] = useState<Airport | null>(props.destination);
  const [date, setDate] = useState(props.date);

  // Keep the form in sync when a route is opened from an alert or a notification.
  const [seen, setSeen] = useState({ o: props.origin, d: props.destination, date: props.date });
  if (seen.o !== props.origin || seen.d !== props.destination || seen.date !== props.date) {
    setSeen({ o: props.origin, d: props.destination, date: props.date });
    setOrigin(props.origin);
    setDestination(props.destination);
    setDate(props.date);
  }

  const submit = (event: FormEvent) => {
    event.preventDefault();
    if (origin && destination) props.onSubmit(origin, destination, date);
  };

  const swap = () => {
    setOrigin(destination);
    setDestination(origin);
  };

  const canSubmit = !!origin && !!destination && origin.iata !== destination.iata && !!date && !props.loading;

  return (
    <form className="card search-form" onSubmit={submit}>
      <AirportInput label="From" value={origin} onChange={setOrigin} />
      <button type="button" className="swap" onClick={swap} aria-label="Swap origin and destination" title="Swap">
        <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
          <path d="M7 4 3 8l4 4M3 8h14M17 20l4-4-4-4M21 16H7" />
        </svg>
      </button>
      <AirportInput label="To" value={destination} onChange={setDestination} />
      <div className="field date">
        <label htmlFor="departure">Departure</label>
        <input id="departure" type="date" value={date} min={todayPlus(0)} max={todayPlus(360)} onChange={(e) => setDate(e.target.value)} />
      </div>
      <button className="btn primary search-btn" type="submit" disabled={!canSubmit}>
        {props.loading ? 'Searching…' : 'Check prices'}
      </button>
    </form>
  );
}
