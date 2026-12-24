import { computed, inject, Injectable, signal } from '@angular/core';
import { catchError, map, Observable, of, Subscription, tap } from 'rxjs';
import { ApiError } from './api/api-error';
import { API_BASE_URL } from './api/api.config';
import { BusinessConnectionResponse } from './api/api-models';
import { PanelApiService } from './api/panel-api.service';
import { toPanelClient, toPanelMessage } from './api/panel-mappers';
import { PanelMessage } from './conversation';
import {
  applyDeliveryChanged,
  applyMessage,
  applyMessageCreated,
  applyMessageRead,
  applySnapshot,
  PanelState,
} from './conversation-state';
import { PanelEvent } from './realtime/event-payloads';
import { PanelEventsService } from './realtime/panel-events.service';

@Injectable({ providedIn: 'root' })
export class PanelStore {
  private readonly api = inject(PanelApiService);
  private readonly events = inject(PanelEventsService);
  private readonly apiBaseUrl = inject(API_BASE_URL);
  private readonly state = signal<PanelState>({
    clients: [],
    selectedClientId: null,
    messages: [],
  });
  private readonly loading = signal(false);
  private readonly error = signal<string | null>(null);
  private readonly businessConnections = signal<BusinessConnectionResponse[]>([]);
  private eventsSubscription: Subscription | null = null;

  readonly clients = computed(() => this.state().clients);
  readonly selectedClientId = computed(() => this.state().selectedClientId);
  readonly selectedClient = computed(
    () =>
      this.state().clients.find(
        (client) => client.id === this.selectedClientId(),
      ) ?? null,
  );
  readonly messages = computed(() => this.state().messages);
  readonly isLoading = this.loading.asReadonly();
  readonly errorMessage = this.error.asReadonly();
  readonly connections = this.businessConnections.asReadonly();

  loadClients(): void {
    this.loading.set(true);
    this.error.set(null);
    this.api.listClients().subscribe({
      next: (clients) => {
        this.state.update((state) =>
          applySnapshot(state, clients.map(toPanelClient)),
        );
        this.loading.set(false);
      },
      error: (error: ApiError) => this.fail(error),
    });
  }

  loadConnections(): void {
    this.api.listBusinessConnections().subscribe({
      next: (connections) => this.businessConnections.set(connections),
      error: (error: ApiError) => this.error.set(error.message),
    });
  }

  selectClient(clientId: string): void {
    this.state.update((state) => ({
      ...state,
      selectedClientId: clientId,
      messages: [],
    }));
    this.loading.set(true);
    this.error.set(null);
    this.api.getConversation(clientId).subscribe({
      next: (messages) => {
        const mapped = messages.map((message) =>
          toPanelMessage(message, this.apiBaseUrl),
        );
        this.state.update((state) => ({ ...state, messages: mapped }));
        this.loading.set(false);
        this.markUnreadAsRead(mapped);
      },
      error: (error: ApiError) => this.fail(error),
    });
  }

  sendMessage(text: string): Observable<boolean> {
    const clientId = this.selectedClientId();
    const content = text.trim();
    if (!clientId || !content) return of(false);
    this.error.set(null);
    return this.api.sendAdvisorMessage(clientId, content).pipe(
      tap((response) => {
        this.state.update((state) =>
          applyMessage(state, toPanelMessage(response, this.apiBaseUrl)),
        );
        this.refreshClients();
      }),
      map(() => true),
      catchError((error: ApiError) => {
        this.error.set(error.message);
        return of(false);
      }),
    );
  }

  sendMedia(file: File, caption: string): Observable<boolean> {
    const clientId = this.selectedClientId();
    if (!clientId) return of(false);
    this.error.set(null);
    return this.api.sendMedia(clientId, file, caption.trim()).pipe(
      tap((response) => {
        this.state.update((state) =>
          applyMessage(state, toPanelMessage(response, this.apiBaseUrl)),
        );
        this.refreshClients();
      }),
      map(() => true),
      catchError((error: ApiError) => {
        this.error.set(error.message);
        return of(false);
      }),
    );
  }

  notifyTyping(clientId: string): void {
    this.api.notifyTyping(clientId).subscribe({ error: () => undefined });
  }

  retryMessage(message: PanelMessage): void {
    if (message.sender !== 'advisor' || message.deliveryStatus !== 'FAILED') {
      return;
    }
    this.error.set(null);
    this.api.retryMessage(message.id).subscribe({
      next: (response) => {
        this.state.update((state) =>
          applyMessage(state, toPanelMessage(response, this.apiBaseUrl)),
        );
      },
      error: (error: ApiError) => this.error.set(error.message),
    });
  }

  connectEvents(): void {
    if (this.eventsSubscription) return;
    this.events.connect();
    this.eventsSubscription = this.events.events$.subscribe((event) =>
      this.applyEvent(event),
    );
  }

  disconnectEvents(): void {
    this.eventsSubscription?.unsubscribe();
    this.eventsSubscription = null;
    this.events.disconnect();
  }

  private applyEvent(event: PanelEvent): void {
    switch (event.type) {
      case 'snapshot':
        this.state.update((state) =>
          applySnapshot(state, event.clients.map(toPanelClient)),
        );
        break;
      case 'message.created':
        this.state.update((state) =>
          applyMessageCreated(
            state,
            toPanelClient(event.client),
            toPanelMessage(event.message, this.apiBaseUrl),
          ),
        );
        break;
      case 'message.read':
        this.state.update((state) =>
          applyMessageRead(
            state,
            toPanelClient(event.client),
            toPanelMessage(event.message, this.apiBaseUrl),
          ),
        );
        break;
      case 'message.delivery_changed':
      case 'message.deleted':
        this.state.update((state) =>
          applyDeliveryChanged(
            state,
            toPanelClient(event.client),
            toPanelMessage(event.message, this.apiBaseUrl),
          ),
        );
        break;
      case 'business.connection_changed':
        this.businessConnections.update((connections) => [
          ...connections.filter(
            (current) =>
              current.businessConnectionId !==
              event.connection.businessConnectionId,
          ),
          event.connection,
        ]);
        break;
    }
  }

  private markUnreadAsRead(messages: readonly PanelMessage[]): void {
    for (const message of messages) {
      if (message.sender !== 'client' || message.readByAdvisor) continue;
      this.api.markAsRead(message.id).subscribe({
        next: (response) => {
          const updated = toPanelMessage(response, this.apiBaseUrl);
          this.state.update((state) => ({
            ...state,
            messages: state.messages.map((current) =>
              current.id === updated.id ? updated : current,
            ),
          }));
        },
        error: (error: ApiError) => this.error.set(error.message),
      });
    }
  }

  private refreshClients(): void {
    this.api.listClients().subscribe({
      next: (clients) =>
        this.state.update((state) =>
          applySnapshot(state, clients.map(toPanelClient)),
        ),
      error: (error: ApiError) => this.error.set(error.message),
    });
  }

  private fail(error: ApiError): void {
    this.error.set(error.message);
    this.loading.set(false);
  }
}
