import { ClientSummaryResponse, MessageResponse } from '../api/api-models';

export type PanelEvent =
  | { type: 'snapshot'; clients: ClientSummaryResponse[] }
  | {
      type: 'message.created' | 'message.read' | 'message.delivery_changed';
      message: MessageResponse;
      client: ClientSummaryResponse;
    };

const MESSAGE_EVENTS = [
  'message.created',
  'message.read',
  'message.delivery_changed',
] as const;

export function parsePanelEvent(
  eventName: string,
  data: string,
): PanelEvent | null {
  let payload: unknown;
  try {
    payload = JSON.parse(data);
  } catch {
    return null;
  }

  if (eventName === 'snapshot') {
    return Array.isArray(payload)
      ? { type: 'snapshot', clients: payload as ClientSummaryResponse[] }
      : null;
  }

  if ((MESSAGE_EVENTS as readonly string[]).includes(eventName)) {
    if (!isMessagePayload(payload)) return null;
    return {
      type: eventName as (typeof MESSAGE_EVENTS)[number],
      message: payload.message,
      client: payload.client,
    };
  }

  return null;
}

function isMessagePayload(
  value: unknown,
): value is { message: MessageResponse; client: ClientSummaryResponse } {
  if (typeof value !== 'object' || value === null) return false;
  const record = value as Record<string, unknown>;
  return (
    typeof record['message'] === 'object' &&
    record['message'] !== null &&
    typeof record['client'] === 'object' &&
    record['client'] !== null
  );
}
