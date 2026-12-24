import { provideHttpClient } from '@angular/common/http';
import {
  HttpTestingController,
  provideHttpClientTesting,
} from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { API_BASE_URL } from './api/api.config';
import { MessageResponse } from './api/api-models';
import { PanelStore } from './panel-store';
import {
  EVENT_SOURCE_FACTORY,
  EventSourceLike,
} from './realtime/event-source.factory';

class FakeEventSource implements EventSourceLike {
  readonly listeners = new Map<string, (event: MessageEvent) => void>();
  closed = false;
  onerror: ((event: Event) => void) | null = null;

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

function messageResponse(
  overrides: Partial<MessageResponse> = {},
): MessageResponse {
  return {
    id: 'm1',
    clientId: 'c1',
    sender: 'CLIENT',
    content: 'Hola',
    deliveryStatus: 'DELIVERED',
    readByAdvisor: false,
    readByClient: false,
    createdAt: '2026-12-16T10:00:00Z',
    sentAt: null,
    deliveredAt: null,
    readAt: null,
    deletedAt: null,
    media: null,
    ...overrides,
  };
}

describe('PanelStore', () => {
  const base = 'http://api.test';
  let store: PanelStore;
  let http: HttpTestingController;
  let source: FakeEventSource;

  beforeEach(() => {
    source = new FakeEventSource();
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: API_BASE_URL, useValue: base },
        { provide: EVENT_SOURCE_FACTORY, useValue: () => source },
      ],
    });
    store = TestBed.inject(PanelStore);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('loads clients', () => {
    store.loadClients();

    http.expectOne(`${base}/api/v1/clients`).flush([CLIENT]);

    expect(store.clients()).toEqual([
      {
        id: 'c1',
        name: 'Ana',
        unreadCount: 1,
        lastMessageAt: '2026-12-16T10:00:00Z',
        channel: 'BOT',
        canReply: true,
        origin: null,
        contactPhone: null,
      },
    ]);
    expect(store.isLoading()).toBe(false);
  });

  it('exposes a load error', () => {
    store.loadClients();

    http
      .expectOne(`${base}/api/v1/clients`)
      .flush(
        { detail: 'No disponible' },
        { status: 503, statusText: 'Service Unavailable' },
      );

    expect(store.errorMessage()).toBe('No disponible');
    expect(store.isLoading()).toBe(false);
  });

  it('loads a conversation and marks only unread client messages', () => {
    store.selectClient('c1');

    http
      .expectOne(`${base}/api/v1/clients/c1/messages`)
      .flush([
        messageResponse(),
        messageResponse({ id: 'm2', sender: 'ADVISOR' }),
      ]);

    http
      .expectOne(`${base}/api/v1/messages/m1/read`)
      .flush(messageResponse({ readByAdvisor: true }));

    expect(store.messages()).toHaveLength(2);
    expect(
      store.messages().find((message) => message.id === 'm1')?.readByAdvisor,
    ).toBe(true);
  });

  it('resolves media URLs in loaded conversation messages', () => {
    store.selectClient('c1');

    http
      .expectOne(`${base}/api/v1/clients/c1/messages`)
      .flush([
        messageResponse({
          id: 'm-media',
          sender: 'ADVISOR',
          media: {
            id: 'media-1',
            kind: 'DOCUMENT',
            fileName: 'a.pdf',
            mimeType: 'application/pdf',
            sizeBytes: 1,
            url: '/api/v1/media/media-1',
          },
        }),
      ]);

    expect(store.messages()[0].media?.url).toBe(
      `${base}/api/v1/media/media-1`,
    );
  });

  it('resolves media URLs in SSE messages', () => {
    store.selectClient('c1');
    http.expectOne(`${base}/api/v1/clients/c1/messages`).flush([]);
    store.connectEvents();

    source.emit(
      'message.created',
      JSON.stringify({
        message: messageResponse({
          id: 'm-sse-media',
          sender: 'ADVISOR',
          media: {
            id: 'media-2',
            kind: 'DOCUMENT',
            fileName: 'b.pdf',
            mimeType: 'application/pdf',
            sizeBytes: 1,
            url: '/api/v1/media/media-2',
          },
        }),
        client: CLIENT,
      }),
    );

    expect(store.messages()[0].media?.url).toBe(
      `${base}/api/v1/media/media-2`,
    );
  });

  it('keeps messages when marking as read fails', () => {
    store.selectClient('c1');

    http
      .expectOne(`${base}/api/v1/clients/c1/messages`)
      .flush([messageResponse()]);

    http
      .expectOne(`${base}/api/v1/messages/m1/read`)
      .flush(
        { detail: 'No se pudo marcar' },
        { status: 500, statusText: 'Internal Server Error' },
      );

    expect(store.messages()).toHaveLength(1);
    expect(store.errorMessage()).toBe('No se pudo marcar');
  });

  it('sends an advisor message and refreshes the client list', () => {
    store.selectClient('c1');
    http.expectOne(`${base}/api/v1/clients/c1/messages`).flush([]);

    store.sendMessage('  Hola  ').subscribe();

    const request = http.expectOne(`${base}/api/v1/clients/c1/messages`);
    expect(request.request.body).toEqual({ content: 'Hola' });
    request.flush(
      messageResponse({
        id: 'm3',
        sender: 'ADVISOR',
        deliveryStatus: 'PENDING',
      }),
    );
    http.expectOne(`${base}/api/v1/clients`).flush([CLIENT]);

    expect(store.messages().some((message) => message.id === 'm3')).toBe(true);
  });

  it('exposes a send error', () => {
    store.selectClient('c1');
    http.expectOne(`${base}/api/v1/clients/c1/messages`).flush([]);

    let sent: boolean | undefined;
    store.sendMessage('Hola').subscribe((value) => (sent = value));

    http
      .expectOne(`${base}/api/v1/clients/c1/messages`)
      .flush(
        { detail: 'Mensaje rechazado' },
        { status: 400, statusText: 'Bad Request' },
      );

    expect(store.errorMessage()).toBe('Mensaje rechazado');
    expect(sent).toBe(false);
  });

  it('retries a failed advisor message', () => {
    store.selectClient('c1');
    http
      .expectOne(`${base}/api/v1/clients/c1/messages`)
      .flush([
        messageResponse({
          id: 'm4',
          sender: 'ADVISOR',
          deliveryStatus: 'FAILED',
        }),
      ]);

    store.retryMessage(store.messages()[0]);

    http
      .expectOne(`${base}/api/v1/messages/m4/retry`)
      .flush(
        messageResponse({
          id: 'm4',
          sender: 'ADVISOR',
          deliveryStatus: 'PENDING',
        }),
      );

    expect(store.messages()[0].deliveryStatus).toBe('PENDING');
  });

  it('applies a snapshot from SSE', () => {
    store.connectEvents();

    source.emit('snapshot', JSON.stringify([CLIENT]));

    expect(store.clients().map((client) => client.id)).toEqual(['c1']);
  });

  it('applies a created message once', () => {
    store.connectEvents();
    const payload = JSON.stringify({
      message: messageResponse({ id: 'm6', sender: 'CLIENT' }),
      client: { ...CLIENT, unreadCount: 2 },
    });

    source.emit('message.created', payload);
    source.emit('message.created', payload);

    expect(store.clients()).toHaveLength(1);
    expect(store.clients()[0].unreadCount).toBe(2);
  });

  it('applies a read event to the client summary', () => {
    store.connectEvents();

    source.emit(
      'message.read',
      JSON.stringify({
        message: messageResponse({ id: 'm7', readByAdvisor: true }),
        client: { ...CLIENT, unreadCount: 0 },
      }),
    );

    expect(store.clients()[0].unreadCount).toBe(0);
  });

  it('applies a delivery change to an open message', () => {
    store.selectClient('c1');
    http.expectOne(`${base}/api/v1/clients/c1/messages`).flush([]);
    store.connectEvents();

    source.emit(
      'message.created',
      JSON.stringify({
        message: messageResponse({
          id: 'm8',
          sender: 'ADVISOR',
          deliveryStatus: 'PENDING',
        }),
        client: CLIENT,
      }),
    );
    source.emit(
      'message.delivery_changed',
      JSON.stringify({
        message: messageResponse({
          id: 'm8',
          sender: 'ADVISOR',
          deliveryStatus: 'FAILED',
        }),
        client: CLIENT,
      }),
    );

    expect(store.messages()[0].deliveryStatus).toBe('FAILED');
  });

  it('applies a business connection event', () => {
    store.connectEvents();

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

    expect(store.connections()).toHaveLength(1);
    expect(store.connections()[0].businessConnectionId).toBe('b1');
  });

  it('marks a message as deleted from an SSE event', () => {
    store.selectClient('c1');
    http.expectOne(`${base}/api/v1/clients/c1/messages`).flush([]);
    store.connectEvents();

    source.emit(
      'message.created',
      JSON.stringify({ message: messageResponse(), client: CLIENT }),
    );
    source.emit(
      'message.deleted',
      JSON.stringify({
        message: messageResponse({ deletedAt: '2026-12-17T10:05:00Z' }),
        client: CLIENT,
      }),
    );

    expect(store.messages()[0].deletedAt).toBe('2026-12-17T10:05:00Z');
  });

  it('closes the stream when disconnecting events', () => {
    store.connectEvents();

    store.disconnectEvents();

    expect(source.closed).toBe(true);
  });

  it('sends media for the selected client', () => {
    store.selectClient('c1');
    http.expectOne(`${base}/api/v1/clients/c1/messages`).flush([]);
    const file = new File(['x'], 'a.pdf', { type: 'application/pdf' });

    store.sendMedia(file, 'Hola').subscribe();

    const request = http.expectOne(`${base}/api/v1/clients/c1/media`);
    expect(request.request.method).toBe('POST');
    request.flush(messageResponse({
      id: 'm9',
      media: {
        id: 'media-1',
        kind: 'DOCUMENT',
        fileName: 'a.pdf',
        mimeType: 'application/pdf',
        sizeBytes: 1,
        url: '/api/v1/media/media-1',
      },
    }));
    http.expectOne(`${base}/api/v1/clients`).flush([CLIENT]);

    const sent = store.messages().find((message) => message.id === 'm9');
    expect(sent).toBeDefined();
    expect(sent?.media?.url).toBe(`${base}/api/v1/media/media-1`);
  });

  it('notifies typing through the API', () => {
    store.notifyTyping('c1');

    const request = http.expectOne(`${base}/api/v1/clients/c1/typing`);
    expect(request.request.method).toBe('POST');
    request.flush(null, { status: 204, statusText: 'No Content' });
  });

  it('ignores typing errors', () => {
    store.notifyTyping('c1');

    http
      .expectOne(`${base}/api/v1/clients/c1/typing`)
      .flush(
        { detail: 'Fallo' },
        { status: 500, statusText: 'Internal Server Error' },
      );

    expect(store.errorMessage()).toBeNull();
  });

  it('does not retry a message that is not failed', () => {
    store.selectClient('c1');
    http
      .expectOne(`${base}/api/v1/clients/c1/messages`)
      .flush([
        messageResponse({
          id: 'm5',
          sender: 'ADVISOR',
          deliveryStatus: 'PENDING',
        }),
      ]);

    store.retryMessage(store.messages()[0]);

    http.expectNone(`${base}/api/v1/messages/m5/retry`);
  });
});
