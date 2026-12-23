import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { catchError, Observable, throwError } from 'rxjs';
import { API_BASE_URL } from './api.config';
import { toApiError } from './api-error';
import {
  BusinessConnectionResponse,
  ClientSummaryResponse,
  MessageResponse,
} from './api-models';

@Injectable({ providedIn: 'root' })
export class PanelApiService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = inject(API_BASE_URL);

  listClients(): Observable<ClientSummaryResponse[]> {
    return this.http
      .get<ClientSummaryResponse[]>(`${this.baseUrl}/api/v1/clients`)
      .pipe(catchError((error) => this.fail(error)));
  }

  listBusinessConnections(): Observable<BusinessConnectionResponse[]> {
    return this.http
      .get<BusinessConnectionResponse[]>(
        `${this.baseUrl}/api/v1/business/connections`,
      )
      .pipe(catchError((error) => this.fail(error)));
  }

  getConversation(clientId: string): Observable<MessageResponse[]> {
    return this.http
      .get<MessageResponse[]>(
        `${this.baseUrl}/api/v1/clients/${clientId}/messages`,
      )
      .pipe(catchError((error) => this.fail(error)));
  }

  sendAdvisorMessage(
    clientId: string,
    content: string,
  ): Observable<MessageResponse> {
    return this.http
      .post<MessageResponse>(
        `${this.baseUrl}/api/v1/clients/${clientId}/messages`,
        { content },
      )
      .pipe(catchError((error) => this.fail(error)));
  }

  sendMedia(
    clientId: string,
    file: File,
    caption?: string,
  ): Observable<MessageResponse> {
    const form = new FormData();
    form.append('file', file);
    if (caption) form.append('caption', caption);
    return this.http
      .post<MessageResponse>(
        `${this.baseUrl}/api/v1/clients/${clientId}/media`,
        form,
      )
      .pipe(catchError((error) => this.fail(error)));
  }

  notifyTyping(clientId: string): Observable<void> {
    return this.http
      .post<void>(`${this.baseUrl}/api/v1/clients/${clientId}/typing`, null)
      .pipe(catchError((error) => this.fail(error)));
  }

  markAsRead(messageId: string): Observable<MessageResponse> {
    return this.http
      .patch<MessageResponse>(
        `${this.baseUrl}/api/v1/messages/${messageId}/read`,
        null,
      )
      .pipe(catchError((error) => this.fail(error)));
  }

  retryMessage(messageId: string): Observable<MessageResponse> {
    return this.http
      .post<MessageResponse>(
        `${this.baseUrl}/api/v1/messages/${messageId}/retry`,
        null,
      )
      .pipe(catchError((error) => this.fail(error)));
  }

  private fail(error: HttpErrorResponse): Observable<never> {
    return throwError(() => toApiError(error));
  }
}
