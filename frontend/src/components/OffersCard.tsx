import { formatDate, formatPrice, stopsLabel, timeAgo } from '../lib/format';
import type { Airport, SearchResult } from '../lib/types';

interface Props {
  origin: Airport;
  destination: Airport;
  result: SearchResult;
}

const insightText = {
  LOW: 'Good price',
  TYPICAL: 'Typical price',
  HIGH: 'Pricey right now',
} as const;

export default function OffersCard({ origin, destination, result }: Props) {
  const best = result.offers[0];
  const insight = result.insight;
  const demo = result.provider === 'simulated';

  return (
    <section className="card offers">
      <header className="route-head">
        <div>
          <h2>
            {origin.city} <span className="arrow">→</span> {destination.city}
          </h2>
          <p className="muted">
            {formatDate(result.date)} · {origin.iata} – {destination.iata}
          </p>
        </div>
        {best && (
          <div className="best">
            <span className="label">Lowest now</span>
            <span className="price">{formatPrice(best.price, best.currency)}</span>
          </div>
        )}
      </header>

      {insight && (
        <div className={`insight ${insight.level.toLowerCase()}`}>
          <strong>{insightText[insight.level]}</strong>
          <span>
            {insight.percentVsMedian === 0
              ? 'in line with the 30-day median'
              : `${Math.abs(insight.percentVsMedian)}% ${insight.percentVsMedian < 0 ? 'below' : 'above'} the 30-day median`}
            {' · '}30-day low {formatPrice(insight.min30d, best?.currency ?? 'PLN')}
          </span>
        </div>
      )}

      {result.offers.length === 0 ? (
        <div className="empty">No fares found for this route and date. Try another day.</div>
      ) : (
        <ul className="offer-list">
          {result.offers.map((offer, index) => (
            <li key={`${offer.airline}-${index}`} className={index === 0 ? 'cheapest' : ''}>
              <div className="airline">
                <span className="avatar">{(offer.airline ?? '?').slice(0, 2).toUpperCase()}</span>
                <div>
                  <strong>{offer.airline ?? 'Airline'}</strong>
                  <small>{stopsLabel(offer.transfers)}</small>
                </div>
              </div>
              <div className="cost">
                <strong>{formatPrice(offer.price, offer.currency)}</strong>
                {offer.deepLink ? (
                  <a className="btn small" href={offer.deepLink} target="_blank" rel="noopener noreferrer sponsored">
                    Book
                  </a>
                ) : null}
              </div>
            </li>
          ))}
        </ul>
      )}

      <footer className="source">
        <span className={`dot ${demo ? 'demo' : 'live'}`} />
        {demo ? 'Simulated demo prices' : 'Aviasales prices found in the last 48 hours'} · updated {timeAgo(result.fetchedAt)}
      </footer>
    </section>
  );
}
