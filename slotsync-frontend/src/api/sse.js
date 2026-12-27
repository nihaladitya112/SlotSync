/**
 * Lightweight Server-Sent Events (SSE) client built on fetch + ReadableStream.
 * Unlike native EventSource, this supports Authorization headers so JWTs are never
 * exposed in query strings or server access logs. Automatically reconnects on drop.
 */
export function subscribeSSE(url, { token, onEvent, onStatus } = {}) {
  let closed = false;
  let controller = null;
  let retryTimer = null;
  let retryDelayMs = 1500;

  const connect = async () => {
    if (closed) return;
    controller = new AbortController();

    try {
      const headers = { Accept: 'text/event-stream' };
      if (token) {
        headers.Authorization = `Bearer ${token}`;
      }

      const response = await fetch(url, {
        method: 'GET',
        headers,
        signal: controller.signal,
        cache: 'no-store',
      });

      if (!response.ok || !response.body) {
        throw new Error(`SSE HTTP ${response.status}`);
      }

      retryDelayMs = 1500;
      onStatus?.(true);

      const reader = response.body.getReader();
      const decoder = new TextDecoder();
      let buffer = '';

      while (!closed) {
        const { value, done } = await reader.read();
        if (done) break;
        buffer += decoder.decode(value, { stream: true });

        // SSE events are separated by blank lines (\n\n or \r\n\r\n)
        const normalized = buffer.replace(/\r\n/g, '\n');
        const parts = normalized.split('\n\n');
        buffer = parts.pop() || '';

        for (const chunk of parts) {
          if (!chunk || chunk.startsWith(':')) continue;
          let eventName = 'message';
          const dataLines = [];

          for (const line of chunk.split('\n')) {
            if (line.startsWith(':')) continue;
            if (line.startsWith('event:')) {
              eventName = line.slice(6).trim();
            } else if (line.startsWith('data:')) {
              dataLines.push(line.slice(5).trim());
            }
          }

          if (dataLines.length === 0) continue;
          const raw = dataLines.join('\n');
          let parsed = raw;
          try {
            parsed = JSON.parse(raw);
          } catch {
            // Leave non-JSON payloads as raw string
          }
          onEvent?.(eventName, parsed);
        }
      }

      if (!closed) {
        onStatus?.(false);
        scheduleReconnect();
      }
    } catch (err) {
      if (closed || err?.name === 'AbortError') return;
      onStatus?.(false);
      scheduleReconnect();
    }
  };

  const scheduleReconnect = () => {
    if (closed) return;
    clearTimeout(retryTimer);
    retryTimer = setTimeout(connect, retryDelayMs);
    retryDelayMs = Math.min(retryDelayMs * 2, 15000);
  };

  connect();

  return () => {
    closed = true;
    clearTimeout(retryTimer);
    controller?.abort();
    onStatus?.(false);
  };
}
