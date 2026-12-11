import { useEffect, useId, useRef, useState } from 'react';
import type { ChangeEvent, KeyboardEvent } from 'react';
import { api } from '../lib/api';
import type { Airport } from '../lib/types';

interface Props {
  label: string;
  value: Airport | null;
  onChange: (airport: Airport) => void;
}

const display = (a: Airport) => `${a.city} (${a.iata})`;

export default function AirportInput({ label, value, onChange }: Props) {
  const id = useId();
  const [text, setText] = useState(value ? display(value) : '');
  const [options, setOptions] = useState<Airport[]>([]);
  const [open, setOpen] = useState(false);
  const [active, setActive] = useState(0);
  const timer = useRef<number | undefined>(undefined);
  const wrapper = useRef<HTMLDivElement>(null);

  useEffect(() => {
    setText(value ? display(value) : '');
  }, [value]);

  useEffect(() => {
    const close = (event: MouseEvent) => {
      if (wrapper.current && !wrapper.current.contains(event.target as Node)) {
        setOpen(false);
        setText(value ? display(value) : '');
      }
    };
    document.addEventListener('mousedown', close);
    return () => document.removeEventListener('mousedown', close);
  }, [value]);

  const load = (query: string) => {
    window.clearTimeout(timer.current);
    timer.current = window.setTimeout(async () => {
      try {
        setOptions(await api.airports(query));
        setActive(0);
      } catch {
        setOptions([]);
      }
    }, 140);
  };

  const choose = (airport: Airport) => {
    onChange(airport);
    setOpen(false);
  };

  const onInput = (event: ChangeEvent<HTMLInputElement>) => {
    setText(event.target.value);
    setOpen(true);
    load(event.target.value);
  };

  const onKeyDown = (event: KeyboardEvent<HTMLInputElement>) => {
    if (event.key === 'ArrowDown') {
      event.preventDefault();
      setOpen(true);
      setActive((i) => Math.min(i + 1, options.length - 1));
    } else if (event.key === 'ArrowUp') {
      event.preventDefault();
      setActive((i) => Math.max(i - 1, 0));
    } else if (event.key === 'Enter' && open && options[active]) {
      event.preventDefault();
      choose(options[active]);
    } else if (event.key === 'Escape') {
      setOpen(false);
    }
  };

  return (
    <div className="field airport" ref={wrapper}>
      <label htmlFor={id}>{label}</label>
      <input
        id={id}
        value={text}
        autoComplete="off"
        placeholder="City or airport code"
        role="combobox"
        aria-expanded={open}
        aria-controls={`${id}-list`}
        onFocus={(e) => {
          e.currentTarget.select();
          setOpen(true);
          load('');
        }}
        onChange={onInput}
        onKeyDown={onKeyDown}
      />
      {open && options.length > 0 && (
        <ul className="suggestions" id={`${id}-list`} role="listbox">
          {options.map((airport, index) => (
            <li
              key={airport.iata}
              role="option"
              aria-selected={index === active}
              className={index === active ? 'active' : ''}
              onMouseEnter={() => setActive(index)}
              onMouseDown={(e) => {
                e.preventDefault();
                choose(airport);
              }}
            >
              <span className="code">{airport.iata}</span>
              <span className="where">
                <strong>{airport.city}</strong>
                <small>
                  {airport.name} · {airport.country}
                </small>
              </span>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
