export interface Airport {
  iata: string;
  name: string;
  city: string;
  country: string;
  lat: number;
  lon: number;
}

export interface Offer {
  origin: string;
  destination: string;
  departureDate: string;
  price: number;
  currency: string;
  airline: string | null;
  transfers: number;
  deepLink: string | null;
  provider: string;
  observedAt: string;
}

export type InsightLevel = 'LOW' | 'TYPICAL' | 'HIGH';

export interface Insight {
  level: InsightLevel;
  percentVsMedian: number;
  median30d: number;
  min30d: number;
}

export interface SearchResult {
  origin: string;
  destination: string;
  date: string;
  provider: string;
  offers: Offer[];
  insight: Insight | null;
  fetchedAt: string;
}

export interface HistoryPoint {
  observedAt: string;
  price: number;
}

export interface HistoryResponse {
  currency: string;
  provider: string;
  points: HistoryPoint[];
}

export interface Meta {
  provider: string;
  currency: string;
}

export interface User {
  id: number;
  email: string;
}

export interface AuthResponse {
  token: string;
  user: User;
}

export interface Alert {
  id: number;
  origin: string;
  destination: string;
  departureDate: string;
  maxPrice: number;
  currency: string;
  active: boolean;
  lastNotifiedPrice: number | null;
  lastNotifiedAt: string | null;
  createdAt: string;
  currentPrice: number | null;
  currentPriceAt: string | null;
}

export interface AppNotification {
  id: number;
  message: string;
  price: number | null;
  currency: string | null;
  origin: string | null;
  destination: string | null;
  departureDate: string | null;
  deepLink: string | null;
  createdAt: string;
  read: boolean;
}

export interface NotificationPage {
  unread: number;
  items: AppNotification[];
}

export interface PriceEvent {
  origin: string;
  destination: string;
  departureDate: string;
  price: number;
  currency: string;
  observedAt: string;
}
