import { provideHttpClient } from '@angular/common/http';
import {
  HttpTestingController,
  provideHttpClientTesting,
} from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { API_BASE_URL } from './api.config';
import { PanelApiService } from './panel-api.service';

const MESSAGE = {
  id: 'message-1',
  clientId: 'client-1',
  sender: 'ADVISOR' as const,
  content: 'Hola',
  deliveryStatus: 'PENDING' as const,
  readByAdvisor: false,
  readByClient: false,
  createdAt: '2026-12-16T10:00:00Z',
  sentAt: null,
  deliveredAt: null,
  readAt: null,
  deletedAt: null,
};

describe('PanelApiService', () => {
  let service: PanelApiService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: API_BASE_URL, useValue: 'http://api.test' },
      ],
    });
    service = TestBed.inject(PanelApiService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('lists clients with GET', () => {
    service.listClients().subscribe((clients) => expect(clients).toEqual([]));

    const request = http.expectOne('http://api.test/api/v1/clients');
    expect(request.request.method).toBe('GET');
    request.flush([]);
  });

  it('lists business connections with GET', () => {
    service.listBusinessConnections().subscribe();

    const request = http.expectOne(
      'http://api.test/api/v1/business/connections',
    );
    expect(request.request.method).toBe('GET');
    request.flush([]);
  });

  it('loads a conversation with GET', () => {
    service.getConversation('client-1').subscribe();

    const request = http.expectOne(
      'http://api.test/api/v1/clients/client-1/messages',
    );
    expect(request.request.method).toBe('GET');
    request.flush([]);
  });

  it('sends an advisor message with POST and body', () => {
    service.sendAdvisorMessage('client-1', 'Hola').subscribe();

    const request = http.expectOne(
      'http://api.test/api/v1/clients/client-1/messages',
    );
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({ content: 'Hola' });
    request.flush(MESSAGE);
  });

  it('sends media as multipart POST', () => {
    const file = new File(['x'], 'a.pdf', { type: 'application/pdf' });

    service.sendMedia('client-1', file, 'Hola').subscribe();

    const request = http.expectOne(
      'http://api.test/api/v1/clients/client-1/media',
    );
    expect(request.request.method).toBe('POST');
    expect(request.request.body instanceof FormData).toBe(true);
    request.flush(MESSAGE);
  });

  it('notifies typing with POST', () => {
    service.notifyTyping('client-1').subscribe();

    const request = http.expectOne(
      'http://api.test/api/v1/clients/client-1/typing',
    );
    expect(request.request.method).toBe('POST');
    request.flush(null, { status: 204, statusText: 'No Content' });
  });

  it('marks a message as read with PATCH', () => {
    service.markAsRead('message-1').subscribe();

    const request = http.expectOne(
      'http://api.test/api/v1/messages/message-1/read',
    );
    expect(request.request.method).toBe('PATCH');
    request.flush(MESSAGE);
  });

  it('retries a message with POST', () => {
    service.retryMessage('message-1').subscribe();

    const request = http.expectOne(
      'http://api.test/api/v1/messages/message-1/retry',
    );
    expect(request.request.method).toBe('POST');
    request.flush(MESSAGE);
  });

  it('normalizes a ProblemDetail error', () => {
    let captured: unknown;

    service.listClients().subscribe({
      error: (error) => (captured = error),
    });

    http
      .expectOne('http://api.test/api/v1/clients')
      .flush(
        { detail: 'Base de datos no disponible' },
        { status: 503, statusText: 'Service Unavailable' },
      );

    expect(captured).toEqual({
      status: 503,
      message: 'Base de datos no disponible',
    });
  });

  it('falls back when the error has no detail', () => {
    let captured: unknown;

    service.listClients().subscribe({
      error: (error) => (captured = error),
    });

    http
      .expectOne('http://api.test/api/v1/clients')
      .flush(null, { status: 500, statusText: 'Internal Server Error' });

    expect(captured).toEqual({
      status: 500,
      message: 'No se pudo completar la operación',
    });
  });
});
