import {
  BusinessConnectionResponse,
  ClientSummaryResponse,
  MessageResponse,
} from '../api/api-models';

export type PanelEvent =
  | { type: 'snapshot'; clients: ClientSummaryResponse[] }
  | {
      type:
        | 'message.created'
        | 'message.read'
        | 'message.delivery_changed'
        | 'message.deleted';
      message: MessageResponse;
      client: ClientSummaryResponse;
    }
  | { type: 'business.connection_changed'; connection: BusinessConnectionResponse };

const MESSAGE_EVENTS = [
  'message.created',
  'message.read',
  'message.delivery_changed',
  'message.deleted',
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

  if (eventName === 'business.connection_changed') {
    return isBusinessConnection(payload)
      ? { type: 'business.connection_changed', connection: payload }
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

function isBusinessConnection(value: unknown): value is BusinessConnectionResponse {
  if (typeof value !== 'object' || value === null) return false;
  return typeof (value as Record<string, unknown>)['businessConnectionId'] === 'string';
}
