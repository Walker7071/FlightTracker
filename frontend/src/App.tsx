import { lazy, Suspense, useCallback, useEffect, useMemo, useRef, useState } from 'react';
import AlertCreator from './components/AlertCreator';
import AlertsView from './components/AlertsView';
import AuthModal from './components/AuthModal';
import NotificationBell from './components/NotificationBell';
import OffersCard from './components/OffersCard';
import SearchForm from './components/SearchForm';
import Toasts from './components/Toasts';
import type { Toast } from './components/Toasts';
import { api, ApiError, setUnauthorizedHandler, tokenStore } from './lib/api';
import { todayPlus } from './lib/format';
import { openStream } from './lib/stream';
import type {
  Airport,
  Alert,
  AppNotification,
  AuthResponse,
  HistoryPoint,
  Meta,
  PriceEvent,
  SearchResult,
  User,
} from './lib/types';

const PriceChart = lazy(() => import('./components/PriceChart'));

interface Route {
  origin: Airport;
  destination: Airport;
  date: string;
}

const POPULAR = [
  ['KRK', 'BCN'],
  ['WAW', 'LIS'],
  ['GDN', 'LHR'],
  ['KTW', 'FCO'],
  ['POZ', 'ATH'],
];

const sameRoute = (a: { origin: string; destination: string; date: string }, b: { origin: string; destination: string; date: string }) =>
  a.origin === b.origin && a.destination === b.destination && a.date === b.date;

async function airportByCode(code: string): Promise<Airport | null> {
  const list = await api.airports(code);
  return list.find((a) => a.iata === code) ?? null;
}

export default function App() {
  const [meta, setMeta] = useState<Meta | null>(null);
  const [view, setView] = useState<'search' | 'alerts'>('search');
  const [route, setRoute] = useState<Route | null>(null);
  const [formKey, setFormKey] = useState(0);
  const [result, setResult] = useState<SearchResult | null>(null);
  const [history, setHistory] = useState<HistoryPoint[]>([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  const [user, setUser] = useState<User | null>(null);
  const [authOpen, setAuthOpen] = useState(false);
  const [alerts, setAlerts] = useState<Alert[]>([]);
  const [alertsLoading, setAlertsLoading] = useState(false);
  const [notifications, setNotifications] = useState<AppNotification[]>([]);
  const [unread, setUnread] = useState(0);
  const [toasts, setToasts] = useState<Toast[]>([]);

  const routeRef = useRef<Route | null>(null);
  const requestId = useRef(0);
  const toastId = useRef(0);

  const toast = useCallback((kind: Toast['kind'], text: string) => {
    const id = ++toastId.current;
    setToasts((t) => [...t.slice(-3), { id, kind, text }]);
    window.setTimeout(() => setToasts((t) => t.filter((x) => x.id !== id)), 6000);
  }, []);

  const signOut = useCallback(() => {
    tokenStore.clear();
    setUser(null);
    setAlerts([]);
    setNotifications([]);
    setUnread(0);
    setView('search');
  }, []);

  // ───────── searching ─────────
  const load = useCallback(async (next: Route, silent = false) => {
    const id = ++requestId.current;
    if (!silent) {
      setLoading(true);
      setError('');
    }
    try {
      // The search stores the first price points of a new route, so the history is requested after it.
      const searchResult = await api.search(next.origin.iata, next.destination.iata, next.date);
      const historyResult = await api.history(next.origin.iata, next.destination.iata, next.date);
      if (id !== requestId.current) return;
      setResult(searchResult);
      setHistory(historyResult.points);
    } catch (e) {
      if (id !== requestId.current || silent) return;
      setResult(null);
      setHistory([]);
      setError(e instanceof ApiError ? e.message : 'Search failed');
    } finally {
      if (id === requestId.current && !silent) setLoading(false);
    }
  }, []);

  const search = useCallback(
    (origin: Airport, destination: Airport, date: string) => {
      const next = { origin, destination, date };
      routeRef.current = next;
      setRoute(next);
      setView('search');
      void load(next);
    },
    [load],
  );

  const openRoute = useCallback(
    async (origin: string, destination: string, date: string) => {
      try {
        const [o, d] = await Promise.all([airportByCode(origin), airportByCode(destination)]);
        if (o && d) {
          const bounded = date < todayPlus(0) ? todayPlus(0) : date;
          search(o, d, bounded);
          setFormKey((k) => k + 1);
        }
      } catch {
        toast('error', 'Could not open that route');
      }
    },
    [search, toast],
  );

  // ───────── start-up ─────────
  useEffect(() => {
    setUnauthorizedHandler(() => {
      signOut();
      toast('info', 'Your session expired, please sign in again.');
    });
    api.meta().then(setMeta).catch(() => undefined);
    void openRoute('KRK', 'BCN', todayPlus(30));
    if (tokenStore.get()) {
      api.me().then(setUser).catch(() => tokenStore.clear());
    }
  }, [openRoute, signOut, toast]);

  // ───────── account data ─────────
  const refreshAlerts = useCallback(async () => {
    try {
      setAlerts(await api.alerts());
    } catch {
      /* handled by the unauthorized handler */
    }
  }, []);

  const refreshNotifications = useCallback(async () => {
    try {
      const page = await api.notifications();
      setNotifications(page.items);
      setUnread(page.unread);
    } catch {
      /* ignore */
    }
  }, []);

  useEffect(() => {
    if (!user) return;
    setAlertsLoading(true);
    void refreshAlerts().finally(() => setAlertsLoading(false));
    void refreshNotifications();
  }, [user, refreshAlerts, refreshNotifications]);

  // ───────── live updates ─────────
  useEffect(() => {
    if (!user) return;
    return openStream((event, data) => {
      if (event === 'price') {
        const p = data as PriceEvent;
        const current = routeRef.current;
        if (current && p.origin === current.origin.iata && p.destination === current.destination.iata && p.departureDate === current.date) {
          void load(current, true);
        }
        void refreshAlerts();
      } else if (event === 'notification') {
        const n = data as AppNotification;
        setNotifications((list) => [n, ...list.filter((x) => x.id !== n.id)].slice(0, 30));
        setUnread((u) => u + 1);
        toast('alert', `Price alert: ${n.message}`);
        void refreshAlerts();
      }
    });
  }, [user, load, refreshAlerts, toast]);

  // Visitors without an account get a gentle refresh while the page is visible.
  useEffect(() => {
    const timer = window.setInterval(() => {
      if (document.visibilityState === 'visible' && routeRef.current) void load(routeRef.current, true);
    }, 60_000);
    return () => window.clearInterval(timer);
  }, [load]);

  // ───────── actions ─────────
  const onAuth = (auth: AuthResponse) => {
    tokenStore.set(auth.token);
    setUser(auth.user);
    setAuthOpen(false);
    toast('success', `Signed in as ${auth.user.email}`);
  };

  const createAlert = async (maxPrice: number) => {
    if (!route) return;
    try {
      const created = await api.createAlert(route.origin.iata, route.destination.iata, route.date, maxPrice);
      await refreshAlerts();
      void refreshNotifications();
      toast('success', created.lastNotifiedPrice ? 'Alert created, the price is already below your limit!' : 'Alert created. We will tell you when the price drops.');
    } catch (e) {
      toast('error', e instanceof ApiError ? e.message : 'Could not create the alert');
      throw e;
    }
  };

  const toggleAlert = async (alert: Alert) => {
    try {
      await api.updateAlert(alert.id, { active: !alert.active });
      await refreshAlerts();
    } catch (e) {
      toast('error', e instanceof ApiError ? e.message : 'Could not update the alert');
    }
  };

  const changeLimit = async (alert: Alert, maxPrice: number) => {
    try {
      await api.updateAlert(alert.id, { maxPrice });
      await refreshAlerts();
      void refreshNotifications();
      toast('success', 'Price limit updated');
    } catch (e) {
      toast('error', e instanceof ApiError ? e.message : 'Could not update the alert');
    }
  };

  const deleteAlert = async (alert: Alert) => {
    try {
      await api.deleteAlert(alert.id);
      setAlerts((list) => list.filter((a) => a.id !== alert.id));
    } catch (e) {
      toast('error', e instanceof ApiError ? e.message : 'Could not delete the alert');
    }
  };

  const openNotification = async (n: AppNotification) => {
    if (!n.read) {
      setNotifications((list) => list.map((x) => (x.id === n.id ? { ...x, read: true } : x)));
      setUnread((u) => Math.max(0, u - 1));
      void api.markRead(n.id).catch(() => undefined);
    }
    if (n.origin && n.destination && n.departureDate) void openRoute(n.origin, n.destination, n.departureDate);
  };

  const markAll = async () => {
    setNotifications((list) => list.map((x) => ({ ...x, read: true })));
    setUnread(0);
    await api.markAllRead().catch(() => undefined);
  };

  const routeAlert = useMemo(
    () =>
      route
        ? (alerts.find((a) => sameRoute({ origin: a.origin, destination: a.destination, date: a.departureDate }, { origin: route.origin.iata, destination: route.destination.iata, date: route.date })) ?? null)
        : null,
    [alerts, route],
  );

  const best = result?.offers[0] ?? null;
  const currency = best?.currency ?? meta?.currency ?? 'PLN';
  const demo = (result?.provider ?? meta?.provider) === 'simulated';
  const activeAlerts = alerts.filter((a) => a.active).length;

  return (
    <>
      <div className="backdrop" aria-hidden="true" />
      <header className="topbar">
        <div className="bar">
          <a className="logo" href="/" onClick={(e) => { e.preventDefault(); setView('search'); }}>
            <svg viewBox="0 0 64 64" width="30" height="30" aria-hidden="true">
              <defs>
                <linearGradient id="lg" x1="0" y1="0" x2="1" y2="1">
                  <stop offset="0" stopColor="#22d3ee" />
                  <stop offset="1" stopColor="#8b5cf6" />
                </linearGradient>
              </defs>
              <path d="M54 10 12 27l13 6 4 15 7-10 11 6z" fill="url(#lg)" />
            </svg>
            <span>Flight<b>Tracker</b></span>
          </a>
          <nav aria-label="Main">
            <button className={view === 'search' ? 'tab active' : 'tab'} onClick={() => setView('search')}>Search</button>
            <button
              className={view === 'alerts' ? 'tab active' : 'tab'}
              onClick={() => (user ? setView('alerts') : setAuthOpen(true))}
            >
              My alerts{activeAlerts > 0 && <span className="count">{activeAlerts}</span>}
            </button>
          </nav>
          <div className="right">
            {meta && (
              <span className={`provider ${demo ? 'demo' : 'live'}`} title={demo ? 'Prices are generated for demonstration' : 'Cached prices from Aviasales'}>
                <i /> {demo ? 'Demo data' : 'Aviasales data'}
              </span>
            )}
            {user ? (
              <>
                <NotificationBell items={notifications} unread={unread} onOpen={openNotification} onMarkAll={markAll} />
                <span className="user" title={user.email}>{user.email}</span>
                <button className="btn ghost small" onClick={signOut}>Sign out</button>
              </>
            ) : (
              <button className="btn small primary" onClick={() => setAuthOpen(true)}>Sign in</button>
            )}
          </div>
        </div>
      </header>

      <main className="container">
        {view === 'search' ? (
          <>
            <section className="hero">
              <h1>Know the <span className="grad">right moment</span> to book.</h1>
              <p>Follow the price of any route, see how it moves over time, and get notified the moment it drops below your limit.</p>
            </section>

            <SearchForm
              key={formKey}
              origin={route?.origin ?? null}
              destination={route?.destination ?? null}
              date={route?.date ?? todayPlus(30)}
              loading={loading}
              onSubmit={search}
            />

            <div className="popular">
              <span className="muted">Try:</span>
              {POPULAR.map(([o, d]) => (
                <button key={o + d} className="chip" onClick={() => void openRoute(o, d, route?.date ?? todayPlus(30))}>
                  {o} → {d}
                </button>
              ))}
            </div>

            {error && <div className="banner error" role="alert">{error}</div>}

            {route && result && !error && (
              <div className="results">
                <div className="col">
                  <OffersCard origin={route.origin} destination={route.destination} result={result} />
                </div>
                <div className="col">
                  <section className="card chart-card">
                    <header>
                      <h3>Price history</h3>
                      <span className="muted">last 14 days</span>
                    </header>
                    <Suspense fallback={<div className="skeleton chart-skeleton" />}>
                      <PriceChart
                        points={history}
                        currency={currency}
                        alertLimit={routeAlert?.active ? routeAlert.maxPrice : null}
                        median={result.insight?.median30d ?? null}
                      />
                    </Suspense>
                    {user && <p className="live-note"><span className="pulse" /> Live: the chart updates as new prices arrive.</p>}
                  </section>
                  <AlertCreator
                    routeLabel={`${route.origin.iata} → ${route.destination.iata}`}
                    currency={currency}
                    bestPrice={best ? best.price : null}
                    low30d={result.insight?.min30d ?? null}
                    existing={routeAlert}
                    loggedIn={!!user}
                    onRequireLogin={() => setAuthOpen(true)}
                    onCreate={createAlert}
                  />
                </div>
              </div>
            )}

            {loading && !result && <div className="skeleton" aria-busy="true" />}
          </>
        ) : (
          <section>
            <div className="page-head">
              <h1>My alerts</h1>
              <p className="muted">We re-check every watched route regularly and notify you when a price reaches your limit.</p>
            </div>
            <AlertsView
              alerts={alerts}
              loading={alertsLoading}
              onOpen={(a) => void openRoute(a.origin, a.destination, a.departureDate)}
              onToggle={toggleAlert}
              onDelete={deleteAlert}
              onChangeLimit={changeLimit}
            />
          </section>
        )}
      </main>

      <footer className="site-footer">
        <p>
          {demo
            ? 'Prices shown are simulated for demonstration. Connect a real data source in the backend configuration.'
            : 'Prices come from the Aviasales Data API and reflect fares found by users in the last 48 hours. Check the final price when booking.'}
        </p>
        <p><a href="https://github.com/Walker7071/flight-tracker" target="_blank" rel="noopener noreferrer">Source code on GitHub</a></p>
      </footer>

      {authOpen && <AuthModal onClose={() => setAuthOpen(false)} onSuccess={onAuth} />}
      <Toasts toasts={toasts} onDismiss={(id) => setToasts((t) => t.filter((x) => x.id !== id))} />
    </>
  );
}
