import { apiUrl, tokenStore } from './api';

export type StreamHandler = (event: string, data: unknown) => void;

/**
 * Subscribes to the server-sent events stream. The browser's EventSource cannot send an Authorization
 * header, so this reads the stream with fetch and parses the "event:" / "data:" lines itself.
 * Reconnects automatically with a short delay. Returns a function that closes the connection.
 */
export function openStream(onEvent: StreamHandler): () => void {
  const controller = new AbortController();
  let stopped = false;

  async function connect() {
    while (!stopped) {
      try {
        const token = tokenStore.get();
        if (!token) return;
        const response = await fetch(apiUrl('/api/stream'), {
          headers: { Authorization: `Bearer ${token}`, Accept: 'text/event-stream' },
          signal: controller.signal,
        });
        if (response.status === 401) return;
        if (!response.ok || !response.body) throw new Error(`stream ${response.status}`);

        const reader = response.body.getReader();
        const decoder = new TextDecoder();
        let buffer = '';
        for (;;) {
          const { value, done } = await reader.read();
          if (done) break;
          buffer += decoder.decode(value, { stream: true });
          let index: number;
          while ((index = buffer.indexOf('\n\n')) >= 0) {
            const block = buffer.slice(0, index);
            buffer = buffer.slice(index + 2);
            const parsed = parseBlock(block);
            if (parsed) onEvent(parsed.event, parsed.data);
          }
        }
      } catch {
        if (stopped) return;
      }
      await new Promise((resolve) => setTimeout(resolve, 3000));
    }
  }

  void connect();
  return () => {
    stopped = true;
    controller.abort();
  };
}

export function parseBlock(block: string): { event: string; data: unknown } | null {
  let event = 'message';
  const dataLines: string[] = [];
  for (const line of block.split('\n')) {
    if (line.startsWith(':')) continue;
    if (line.startsWith('event:')) event = line.slice(6).trim();
    else if (line.startsWith('data:')) dataLines.push(line.slice(5).trimStart());
  }
  if (dataLines.length === 0) return null;
  try {
    return { event, data: JSON.parse(dataLines.join('\n')) };
  } catch {
    return null;
  }
}
