import { describe, expect, it } from 'vitest';
import { formatPrice, stopsLabel, timeAgo, todayPlus } from './format';

describe('format helpers', () => {
  it('formats prices without decimals', () => {
    expect(formatPrice(1234.4, 'PLN')).toContain('1,234');
    expect(formatPrice(99, 'EUR')).toContain('99');
  });

  it('describes elapsed time', () => {
    const now = Date.parse('2027-01-01T12:00:00Z');
    expect(timeAgo('2027-01-01T11:59:40Z', now)).toBe('just now');
    expect(timeAgo('2027-01-01T11:30:00Z', now)).toBe('30 min ago');
    expect(timeAgo('2027-01-01T07:00:00Z', now)).toBe('5 h ago');
    expect(timeAgo('2026-12-30T12:00:00Z', now)).toBe('2 d ago');
  });

  it('labels stops', () => {
    expect(stopsLabel(0)).toBe('Direct');
    expect(stopsLabel(1)).toBe('1 stop');
    expect(stopsLabel(2)).toBe('2 stops');
  });

  it('builds ISO dates relative to today', () => {
    expect(todayPlus(0)).toMatch(/^\d{4}-\d{2}-\d{2}$/);
    expect(todayPlus(30) > todayPlus(0)).toBe(true);
  });
});
