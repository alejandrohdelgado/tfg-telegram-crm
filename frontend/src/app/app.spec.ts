import { TestBed } from '@angular/core/testing';
import { computed, signal, WritableSignal } from '@angular/core';
import { of } from 'rxjs';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { App } from './app';
import { AuthService } from './auth/auth.service';
import { BusinessConnectionResponse } from './api/api-models';
import { PanelClient, PanelMessage } from './conversation';
import { PanelStore } from './panel-store';

function createStore() {
  const clients = signal<PanelClient[]>([]);
  const selectedId = signal<string | null>(null);
  const messages = signal<PanelMessage[]>([]);
  const loading = signal(false);
  const error = signal<string | null>(null);
  const connections = signal<BusinessConnectionResponse[]>([]);
  const store = {
    clients: clients.asReadonly(),
    selectedClientId: selectedId.asReadonly(),
    selectedClient: computed(
      () => clients().find((client) => client.id === selectedId()) ?? null,
    ),
    messages: messages.asReadonly(),
    isLoading: loading.asReadonly(),
    errorMessage: error.asReadonly(),
    connections: connections.asReadonly(),
    loadClients: vi.fn(),
    loadConnections: vi.fn(),
    connectEvents: vi.fn(),
    disconnectEvents: vi.fn(),
    selectClient: vi.fn(),
    sendMessage: vi.fn(() => of(true)),
    sendMedia: vi.fn(() => of(true)),
    retryMessage: vi.fn(),
    notifyTyping: vi.fn(),
  } as unknown as PanelStore;
  return { store, clients, selectedId, messages, loading, error, connections };
}

const CLIENT: PanelClient = {
  id: 'c1',
  name: 'Ana López',
  unreadCount: 2,
  lastMessageAt: '2026-12-16T10:00:00Z',
  channel: 'BOT',
  canReply: true,
  origin: null,
  contactPhone: null,
};

function panelMessage(overrides: Partial<PanelMessage> = {}): PanelMessage {
  return {
    id: 'm1',
    clientId: 'c1',
    text: 'Hola',
    sender: 'client',
    deliveryStatus: 'DELIVERED',
    readByAdvisor: false,
    createdAt: '2026-12-16T10:00:00Z',
    deletedAt: null,
    media: null,
    ...overrides,
  };
}

describe('App', () => {
  let fake: ReturnType<typeof createStore>;
  let authenticated: WritableSignal<boolean>;
  let auth: AuthService;

  beforeEach(() => {
    fake = createStore();
    authenticated = signal(true);
    auth = {
      isAuthenticated: authenticated.asReadonly(),
      login: vi.fn(() => {
        authenticated.set(true);
        return of(true);
      }),
      logout: vi.fn(),
    } as unknown as AuthService;
    TestBed.configureTestingModule({
      imports: [App],
      providers: [
        { provide: PanelStore, useValue: fake.store },
        { provide: AuthService, useValue: auth },
      ],
    });
  });

  it('shows the login form when not authenticated', () => {
    authenticated.set(false);
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('.login-card')).not.toBeNull();
    expect(fixture.nativeElement.querySelector('.app-shell')).toBeNull();
    expect(fake.store.loadClients).not.toHaveBeenCalled();
  });

  it('loads clients and connects events on init', () => {
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();

    expect(fake.store.loadClients).toHaveBeenCalled();
    expect(fake.store.loadConnections).toHaveBeenCalled();
    expect(fake.store.connectEvents).toHaveBeenCalled();
  });

  it('renders the client list', () => {
    fake.clients.set([CLIENT]);
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('Ana López');
  });

  it('retries the load from the error banner', () => {
    fake.error.set('No disponible');
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();

    (
      fixture.nativeElement.querySelector('.retry-button') as HTMLButtonElement
    ).click();

    expect(fake.store.loadClients).toHaveBeenCalledTimes(2);
  });

  it('clears the draft after a successful send', () => {
    fake.clients.set([CLIENT]);
    fake.selectedId.set('c1');
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();
    const textarea = fixture.nativeElement.querySelector(
      '#message-draft',
    ) as HTMLTextAreaElement;

    textarea.value = '  Hola  ';
    textarea.dispatchEvent(new Event('input'));
    fixture.detectChanges();
    (
      fixture.nativeElement.querySelector('.composer button') as HTMLButtonElement
    ).click();
    fixture.detectChanges();

    expect(fake.store.sendMessage).toHaveBeenCalledWith('Hola');
    expect(textarea.value).toBe('');
  });

  it('keeps the draft when the send fails', () => {
    fake.clients.set([CLIENT]);
    fake.selectedId.set('c1');
    (fake.store.sendMessage as ReturnType<typeof vi.fn>).mockReturnValue(
      of(false),
    );
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();
    const textarea = fixture.nativeElement.querySelector(
      '#message-draft',
    ) as HTMLTextAreaElement;

    textarea.value = 'Hola';
    textarea.dispatchEvent(new Event('input'));
    fixture.detectChanges();
    (
      fixture.nativeElement.querySelector('.composer button') as HTMLButtonElement
    ).click();
    fixture.detectChanges();

    expect(textarea.value).toBe('Hola');
  });

  it('labels clients with their unread count', () => {
    fake.clients.set([CLIENT]);
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();

    const button = fixture.nativeElement.querySelector(
      '.client-item',
    ) as HTMLButtonElement;

    expect(button.getAttribute('aria-label')).toBe(
      'Ana López, 2 mensajes sin leer',
    );
  });

  it('describes the retry action and delegates it', () => {
    fake.clients.set([CLIENT]);
    fake.selectedId.set('c1');
    const failed = panelMessage({
      id: 'm1',
      sender: 'advisor',
      deliveryStatus: 'FAILED',
    });
    fake.messages.set([failed]);
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();

    const button = fixture.nativeElement.querySelector(
      '.retry-message',
    ) as HTMLButtonElement;

    expect(button.getAttribute('aria-label')).toContain('Hola');
    button.click();
    expect(fake.store.retryMessage).toHaveBeenCalledWith(failed);
  });

  it('announces the conversation loading state', () => {
    fake.clients.set([CLIENT]);
    fake.selectedId.set('c1');
    fake.loading.set(true);
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();

    const status = fixture.nativeElement.querySelector(
      '[role="status"]',
    ) as HTMLElement;

    expect(status.textContent).toContain('Cargando mensajes');
  });

  it('disables the composer when the conversation cannot reply', () => {
    fake.clients.set([{ ...CLIENT, canReply: false }]);
    fake.selectedId.set('c1');
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();
    const textarea = fixture.nativeElement.querySelector(
      '#message-draft',
    ) as HTMLTextAreaElement;

    textarea.value = 'Hola';
    textarea.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    const button = fixture.nativeElement.querySelector(
      '.composer button',
    ) as HTMLButtonElement;
    expect(button.disabled).toBe(true);
    expect(fixture.nativeElement.textContent).toContain(
      'No se puede responder',
    );
  });

  it('marks a deleted message', () => {
    fake.clients.set([CLIENT]);
    fake.selectedId.set('c1');
    fake.messages.set([
      panelMessage({ deletedAt: '2026-12-16T10:05:00Z' }),
    ]);
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();

    expect(
      fixture.nativeElement.querySelector('.deleted-note')?.textContent,
    ).toContain('Mensaje borrado');
  });

  it('throttles typing notifications while writing', () => {
    fake.clients.set([CLIENT]);
    fake.selectedId.set('c1');
    vi.useFakeTimers();
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();
    const textarea = fixture.nativeElement.querySelector(
      '#message-draft',
    ) as HTMLTextAreaElement;

    vi.setSystemTime(new Date(1000));
    textarea.value = 'H';
    textarea.dispatchEvent(new Event('input'));
    vi.setSystemTime(new Date(2000));
    textarea.value = 'Ho';
    textarea.dispatchEvent(new Event('input'));
    vi.useRealTimers();

    expect(fake.store.notifyTyping).toHaveBeenCalledTimes(1);
  });

  it('shows origin and contact in the conversation header', () => {
    fake.clients.set([
      { ...CLIENT, origin: 'campana', contactPhone: '+34600123456' },
    ]);
    fake.selectedId.set('c1');
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();

    const text = fixture.nativeElement.textContent as string;
    expect(text).toContain('Origen: campana');
    expect(text).toContain('Contacto: +34600123456');
  });

  it('renders image media', () => {
    fake.clients.set([CLIENT]);
    fake.selectedId.set('c1');
    fake.messages.set([
      panelMessage({
        media: {
          id: 'media-1',
          kind: 'PHOTO',
          fileName: 'foto.png',
          mimeType: 'image/png',
          sizeBytes: 1,
          url: '/api/v1/media/media-1',
        },
      }),
    ]);
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();

    const image = fixture.nativeElement.querySelector(
      '.media-image',
    ) as HTMLImageElement;

    expect(image.getAttribute('src')).toBe('/api/v1/media/media-1');
  });

  it('sends the selected file', () => {
    fake.clients.set([CLIENT]);
    fake.selectedId.set('c1');
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();
    const file = new File(['x'], 'a.pdf', { type: 'application/pdf' });

    (
      fixture.componentInstance as unknown as {
        onFileSelected: (event: Event) => void;
      }
    ).onFileSelected({
      target: { files: [file] },
    } as unknown as Event);
    fixture.detectChanges();
    (
      fixture.nativeElement.querySelector('.composer button[type="submit"]') as HTMLButtonElement
    ).click();

    expect(fake.store.sendMedia).toHaveBeenCalledWith(file, '');
  });

  it('offers retry only for failed advisor messages', () => {
    fake.clients.set([CLIENT]);
    fake.selectedId.set('c1');
    fake.messages.set([
      panelMessage({ id: 'm1', sender: 'advisor', deliveryStatus: 'FAILED' }),
      panelMessage({ id: 'm2', sender: 'advisor', deliveryStatus: 'SENT' }),
      panelMessage({ id: 'm3', sender: 'client', deliveryStatus: 'FAILED' }),
    ]);
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();

    expect(
      fixture.nativeElement.querySelectorAll('.retry-message').length,
    ).toBe(1);
  });
});
