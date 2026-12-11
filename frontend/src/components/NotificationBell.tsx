import { useEffect, useRef, useState } from 'react';
import { formatPrice, timeAgo } from '../lib/format';
import type { AppNotification } from '../lib/types';

interface Props {
  items: AppNotification[];
  unread: number;
  onOpen: (notification: AppNotification) => void;
  onMarkAll: () => void;
}

export default function NotificationBell({ items, unread, onOpen, onMarkAll }: Props) {
  const [open, setOpen] = useState(false);
  const ref = useRef<HTMLDivElement>(null);

  useEffect(() => {
    const close = (e: MouseEvent) => {
      if (ref.current && !ref.current.contains(e.target as Node)) setOpen(false);
    };
    document.addEventListener('mousedown', close);
    return () => document.removeEventListener('mousedown', close);
  }, []);

  return (
    <div className="bell" ref={ref}>
      <button className="icon-btn" onClick={() => setOpen((o) => !o)} aria-label={`Notifications, ${unread} unread`} aria-expanded={open}>
        <svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round">
          <path d="M6 8a6 6 0 1 1 12 0c0 7 3 8 3 8H3s3-1 3-8" />
          <path d="M10.3 21a1.94 1.94 0 0 0 3.4 0" />
        </svg>
        {unread > 0 && <span className="badge">{unread > 9 ? '9+' : unread}</span>}
      </button>
      {open && (
        <div className="dropdown" role="dialog" aria-label="Notifications">
          <div className="dropdown-head">
            <strong>Notifications</strong>
            {unread > 0 && (
              <button className="link" onClick={onMarkAll}>
                Mark all read
              </button>
            )}
          </div>
          {items.length === 0 ? (
            <p className="muted pad">No notifications yet. They appear here when a price reaches your limit.</p>
          ) : (
            <ul>
              {items.map((n) => (
                <li key={n.id} className={n.read ? '' : 'unread'}>
                  <button
                    onClick={() => {
                      setOpen(false);
                      onOpen(n);
                    }}
                  >
                    <strong>
                      {n.origin} → {n.destination}
                      {n.price !== null && n.currency ? ` · ${formatPrice(n.price, n.currency)}` : ''}
                    </strong>
                    <span>{n.message}</span>
                    <small>{timeAgo(n.createdAt)}</small>
                  </button>
                </li>
              ))}
            </ul>
          )}
        </div>
      )}
    </div>
  );
}
