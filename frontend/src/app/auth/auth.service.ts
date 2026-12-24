import { HttpClient } from '@angular/common/http';
import { inject, Injectable, signal } from '@angular/core';
import { catchError, map, Observable, of, tap } from 'rxjs';
import { API_BASE_URL } from '../api/api.config';

const STORAGE_KEY = 'panel-auth';

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = inject(API_BASE_URL);
  private readonly authenticated = signal(
    sessionStorage.getItem(STORAGE_KEY) === 'true',
  );

  readonly isAuthenticated = this.authenticated.asReadonly();

  login(username: string, password: string): Observable<boolean> {
    return this.http
      .post<void>(`${this.baseUrl}/api/v1/auth/login`, { username, password })
      .pipe(
        tap(() => {
          sessionStorage.setItem(STORAGE_KEY, 'true');
          this.authenticated.set(true);
        }),
        map(() => true),
        catchError(() => {
          this.authenticated.set(false);
          return of(false);
        }),
      );
  }

  logout(): void {
    sessionStorage.removeItem(STORAGE_KEY);
    this.authenticated.set(false);
  }
}
