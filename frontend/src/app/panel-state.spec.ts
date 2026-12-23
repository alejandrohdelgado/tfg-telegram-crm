import { describe, expect, it } from 'vitest';
import { PanelClient, PanelMessage } from './conversation';
import {
  applyDeliveryChanged,
  applyMessageCreated,
  applyMessageRead,
  applySnapshot,
  PanelState,
} from './conversation-state';

function client(
  id: string,
  unreadCount = 0,
  lastMessageAt: string | null = null,
): PanelClient {
  return {
    id,
    name: `Cliente ${id}`,
    unreadCount,
    lastMessageAt,
    channel: 'BOT',
    canReply: true,
    origin: null,
    contactPhone: null,
  };
}

function message(id: string, overrides: Partial<PanelMessage> = {}): PanelMessage {
  return {
    id,
    clientId: 'c1',
    text: `Mensaje ${id}`,
    sender: 'client',
    deliveryStatus: 'DELIVERED',
    readByAdvisor: false,
    createdAt: '2026-12-16T10:00:00Z',
    deletedAt: null,
    media: null,
    ...overrides,
  };
}

const initialState = (): PanelState => ({
  clients: [client('c1')],
  selectedClientId: 'c1',
  messages: [],
});

describe('applySnapshot', () => {
  it('replaces the client list', () => {
    const state = applySnapshot(initialState(), [client('c2'), client('c3')]);

    expect(state.clients.map((item) => item.id)).toEqual(['c2', 'c3']);
  });
});

describe('applyMessageCreated', () => {
  it('adds the message once and updates the client summary', () => {
    const state = applyMessageCreated(
      initialState(),
      client('c1', 1, '2026-12-16T10:00:00Z'),
      message('m1'),
    );

    expect(state.messages).toHaveLength(1);
    expect(state.clients[0].unreadCount).toBe(1);
  });

  it('deduplicates a message already received by REST', () => {
    const first = applyMessageCreated(
      initialState(),
      client('c1', 1, '2026-12-16T10:00:00Z'),
      message('m1'),
    );
    const second = applyMessageCreated(
      first,
      client('c1', 1, '2026-12-16T10:00:00Z'),
      message('m1'),
    );

    expect(second.messages).toHaveLength(1);
  });

  it('moves the conversation to the top by last message date', () => {
    const state: PanelState = {
      clients: [client('c2', 0, '2026-12-16T11:00:00Z'), client('c1')],
      selectedClientId: 'c1',
      messages: [],
    };

    const result = applyMessageCreated(
      state,
      client('c1', 1, '2026-12-16T12:00:00Z'),
      message('m1'),
    );

    expect(result.clients[0].id).toBe('c1');
  });

  it('does not add another conversation message to the selected one', () => {
    const state = applyMessageCreated(
      initialState(),
      client('c2', 1, '2026-12-16T10:00:00Z'),
      message('m2', { clientId: 'c2' }),
    );

    expect(state.messages).toHaveLength(0);
    expect(state.clients.some((item) => item.id === 'c2')).toBe(true);
  });

  it('orders messages by createdAt and id', () => {
    const later = message('m2', { createdAt: '2026-12-16T11:00:00Z' });
    const earlier = message('m1', { createdAt: '2026-12-16T10:00:00Z' });

    const withLater = applyMessageCreated(initialState(), client('c1'), later);
    const withBoth = applyMessageCreated(withLater, client('c1'), earlier);

    expect(withBoth.messages.map((item) => item.id)).toEqual(['m1', 'm2']);
  });
});

describe('applyMessageRead', () => {
  it('updates the unread count and the message', () => {
    const unread = applyMessageCreated(
      initialState(),
      client('c1', 1, '2026-12-16T10:00:00Z'),
      message('m1'),
    );

    const read = applyMessageRead(
      unread,
      client('c1', 0, '2026-12-16T10:00:00Z'),
      message('m1', { readByAdvisor: true }),
    );

    expect(read.clients[0].unreadCount).toBe(0);
    expect(read.messages[0].readByAdvisor).toBe(true);
  });
});

describe('applyDeliveryChanged', () => {
  it('updates the delivery status of an existing message', () => {
    const pending = applyMessageCreated(
      initialState(),
      client('c1'),
      message('m1', { deliveryStatus: 'PENDING' }),
    );

    const failed = applyDeliveryChanged(
      pending,
      client('c1'),
      message('m1', { deliveryStatus: 'FAILED' }),
    );

    expect(failed.messages[0].deliveryStatus).toBe('FAILED');
  });
});
