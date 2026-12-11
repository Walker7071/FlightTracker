import { Area, AreaChart, CartesianGrid, ReferenceLine, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';
import { formatDateTime, formatPrice } from '../lib/format';
import type { HistoryPoint } from '../lib/types';

interface Props {
  points: HistoryPoint[];
  currency: string;
  alertLimit?: number | null;
  median?: number | null;
}

interface TooltipProps {
  active?: boolean;
  payload?: readonly { payload?: { t: number; price: number } }[];
  currency: string;
}

function ChartTooltip({ active, payload, currency }: TooltipProps) {
  const point = payload?.[0]?.payload;
  if (!active || !point) return null;
  return (
    <div className="chart-tip">
      <strong>{formatPrice(point.price, currency)}</strong>
      <span>{formatDateTime(new Date(point.t).toISOString())}</span>
    </div>
  );
}

export default function PriceChart({ points, currency, alertLimit, median }: Props) {
  if (points.length < 2) {
    return <div className="empty">Not enough history yet. Prices are recorded as they change.</div>;
  }
  const data = points.map((p) => ({ t: new Date(p.observedAt).getTime(), price: Number(p.price) }));
  const prices = data.map((d) => d.price);
  const lowest = Math.min(...prices);
  const highest = Math.max(...prices);
  // Reference lines stretch the axis only when they are reasonably close to the data; a far-away
  // limit would flatten the curve, and Recharts simply does not draw a line outside the axis.
  const nearby = [alertLimit, median].filter(
    (v): v is number => typeof v === 'number' && v >= lowest * 0.7 && v <= highest * 1.3,
  );
  const min = Math.min(lowest, ...nearby);
  const max = Math.max(highest, ...nearby);
  const pad = Math.max((max - min) * 0.12, 5);

  return (
    <div className="chart" role="img" aria-label="Price history chart">
      <ResponsiveContainer width="100%" height={260}>
        <AreaChart data={data} margin={{ top: 10, right: 8, bottom: 0, left: 0 }}>
          <defs>
            <linearGradient id="priceFill" x1="0" y1="0" x2="0" y2="1">
              <stop offset="0%" stopColor="#22d3ee" stopOpacity={0.45} />
              <stop offset="100%" stopColor="#8b5cf6" stopOpacity={0.02} />
            </linearGradient>
            <linearGradient id="priceLine" x1="0" y1="0" x2="1" y2="0">
              <stop offset="0%" stopColor="#8b5cf6" />
              <stop offset="100%" stopColor="#22d3ee" />
            </linearGradient>
          </defs>
          <CartesianGrid stroke="rgba(255,255,255,0.06)" vertical={false} />
          <XAxis
            dataKey="t"
            type="number"
            scale="time"
            domain={['dataMin', 'dataMax']}
            tickFormatter={(t: number) => new Date(t).toLocaleDateString('en-GB', { day: 'numeric', month: 'short' })}
            stroke="#5b6584"
            tickLine={false}
            axisLine={false}
            minTickGap={36}
          />
          <YAxis
            domain={[Math.floor(min - pad), Math.ceil(max + pad)]}
            tickFormatter={(v: number) => String(Math.round(v))}
            stroke="#5b6584"
            tickLine={false}
            axisLine={false}
            width={44}
          />
          <Tooltip content={(p) => <ChartTooltip {...p} currency={currency} />} cursor={{ stroke: 'rgba(255,255,255,0.25)' }} />
          {typeof median === 'number' && (
            <ReferenceLine y={median} stroke="#8c97b8" strokeDasharray="4 4" />
          )}
          {typeof alertLimit === 'number' && (
            <ReferenceLine y={alertLimit} stroke="#fbbf24" strokeDasharray="6 4" />
          )}
          <Area type="monotone" dataKey="price" stroke="url(#priceLine)" strokeWidth={2.5} fill="url(#priceFill)" isAnimationActive={false} />
        </AreaChart>
      </ResponsiveContainer>
      <div className="legend">
        <span><i className="line" /> Lowest price</span>
        {typeof median === 'number' && <span><i className="dash" /> 30-day median</span>}
        {typeof alertLimit === 'number' && <span><i className="dash warn" /> Your limit{alertLimit > highest * 1.3 || alertLimit < lowest * 0.7 ? ' (off the chart)' : ''}</span>}
      </div>
    </div>
  );
}
