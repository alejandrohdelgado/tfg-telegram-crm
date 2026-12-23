import { TestBed } from '@angular/core/testing';
import { beforeEach, describe, expect, it } from 'vitest';
import { API_BASE_URL } from '../api/api.config';
import { PanelEvent } from './event-payloads';
import { EVENT_SOURCE_FACTORY, EventSourceLike } from './event-source.factory';
import { PanelEventsService } from './panel-events.service';

class FakeEventSource implements EventSourceLike {
  readonly listeners = new Map<string, (event: MessageEvent) => void>();
  closed = false;
  onerror: ((event: Event) => void) | null = null;

  constructor(readonly url: string) {}

  addEventListener(
    type: string,
    listener: (event: MessageEvent) => void,
  ): void {
    this.listeners.set(type, listener);
  }

  close(): void {
    this.closed = true;
  }

  emit(type: string, data: string): void {
    this.listeners.get(type)?.(new MessageEvent(type, { data }));
  }
}

describe('PanelEventsService', () => {
  const CLIENT = {
    id: 'c1',
    name: 'Ana',
    telegramChatId: 42,
    unreadCount: 1,
    lastMessageAt: '2026-12-16T10:00:00Z',
    channel: 'BOT',
    canReply: true,
    origin: null,
    contactPhone: null,
  };
  const MESSAGE = {
    id: 'm1',
    clientId: 'c1',
    sender: 'ADVISOR',
    content: 'Hola',
    deliveryStatus: 'PENDING',
    readByAdvisor: false,
    readByClient: false,
    createdAt: '2026-12-16T10:00:00Z',
    sentAt: null,
    deliveredAt: null,
    readAt: null,
    deletedAt: null,
    media: null,
  };

  let source: FakeEventSource;
  let created: number;
  let service: PanelEventsService;
  let received: PanelEvent[];

  beforeEach(() => {
    created = 0;
    source = new FakeEventSource('http://api.test/api/v1/events');
    TestBed.configureTestingModule({
      providers: [
        { provide: API_BASE_URL, useValue: 'http://api.test' },
        {
          provide: EVENT_SOURCE_FACTORY,
          useValue: () => {
            created++;
            return source;
          },
        },
      ],
    });
    service = TestBed.inject(PanelEventsService);
    received = [];
    service.events$.subscribe((event) => received.push(event));
  });

  it('opens one connection and reuses it', () => {
    service.connect();
    service.connect();

    expect(created).toBe(1);
    expect(source.url).toBe('http://api.test/api/v1/events');
  });

  it('parses a snapshot', () => {
    service.connect();

    source.emit('snapshot', JSON.stringify([CLIENT]));

    expect(received).toEqual([{ type: 'snapshot', clients: [CLIENT] }]);
  });

  it('parses a created message with its client summary', () => {
    service.connect();

    source.emit(
      'message.created',
      JSON.stringify({ message: MESSAGE, client: CLIENT }),
    );

    expect(received).toEqual([
      { type: 'message.created', message: MESSAGE, client: CLIENT },
    ]);
  });

  it('parses a delivery change', () => {
    service.connect();

    source.emit(
      'message.delivery_changed',
      JSON.stringify({ message: MESSAGE, client: CLIENT }),
    );

    expect(received[0].type).toBe('message.delivery_changed');
  });

  it('parses a business connection change', () => {
    service.connect();

    source.emit(
      'business.connection_changed',
      JSON.stringify({
        businessConnectionId: 'b1',
        username: 'asesor',
        enabled: true,
        canReply: true,
        canReadMessages: true,
        updatedAt: '2026-12-17T10:00:00Z',
      }),
    );

    expect(received[0].type).toBe('business.connection_changed');
  });

  it('parses a deleted message', () => {
    service.connect();

    source.emit(
      'message.deleted',
      JSON.stringify({ message: MESSAGE, client: CLIENT }),
    );

    expect(received[0].type).toBe('message.deleted');
  });

  it('ignores malformed payloads', () => {
    service.connect();

    source.emit('message.created', 'no-es-json');
    source.emit('snapshot', JSON.stringify({ not: 'an array' }));

    expect(received).toEqual([]);
  });

  it('does not close the stream on a connection error', () => {
    service.connect();

    source.onerror?.(new Event('error'));

    expect(source.closed).toBe(false);
  });

  it('closes the stream on disconnect', () => {
    service.connect();

    service.disconnect();

    expect(source.closed).toBe(true);
  });
});
