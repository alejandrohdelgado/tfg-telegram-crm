import { inject, Injectable } from '@angular/core';
import { Observable, Subject } from 'rxjs';
import { API_BASE_URL } from '../api/api.config';
import { PanelEvent, parsePanelEvent } from './event-payloads';
import {
  EVENT_SOURCE_FACTORY,
  EventSourceLike,
} from './event-source.factory';

const EVENT_NAMES = [
  'snapshot',
  'message.created',
  'message.read',
  'message.delivery_changed',
  'message.deleted',
  'business.connection_changed',
] as const;

@Injectable({ providedIn: 'root' })
export class PanelEventsService {
  private readonly factory = inject(EVENT_SOURCE_FACTORY);
  private readonly baseUrl = inject(API_BASE_URL);
  private readonly events = new Subject<PanelEvent>();
  private source: EventSourceLike | null = null;

  readonly events$: Observable<PanelEvent> = this.events.asObservable();

  connect(): void {
    if (this.source) return;
    const source = this.factory(`${this.baseUrl}/api/v1/events`);
    for (const name of EVENT_NAMES) {
      source.addEventListener(name, (event: MessageEvent) => {
        const parsed = parsePanelEvent(name, event.data);
        if (parsed) this.events.next(parsed);
      });
    }
    source.onerror = () => {
      // EventSource reconecta automáticamente; no cerramos el stream.
    };
    this.source = source;
  }

  disconnect(): void {
    this.source?.close();
    this.source = null;
  }
}
