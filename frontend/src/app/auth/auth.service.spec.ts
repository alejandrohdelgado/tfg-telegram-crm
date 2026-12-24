import { provideHttpClient } from '@angular/common/http';
import {
  HttpTestingController,
  provideHttpClientTesting,
} from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { API_BASE_URL } from '../api/api.config';
import { AuthService } from './auth.service';

describe('AuthService', () => {
  let service: AuthService;
  let http: HttpTestingController;

  beforeEach(() => {
    sessionStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: API_BASE_URL, useValue: 'http://api.test' },
      ],
    });
    service = TestBed.inject(AuthService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('authenticates on success', () => {
    let result: boolean | undefined;
    service.login('Alejandro', 'secreta').subscribe((value) => (result = value));
    const request = http.expectOne('http://api.test/api/v1/auth/login');
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({
      username: 'Alejandro',
      password: 'secreta',
    });

    request.flush(null, { status: 204, statusText: 'No Content' });

    expect(result).toBe(true);
    expect(service.isAuthenticated()).toBe(true);
  });

  it('stays unauthenticated on error', () => {
    let result: boolean | undefined;
    service.login('Alejandro', 'mala').subscribe((value) => (result = value));

    http
      .expectOne('http://api.test/api/v1/auth/login')
      .flush(
        { detail: 'Credenciales inválidas' },
        { status: 401, statusText: 'Unauthorized' },
      );

    expect(result).toBe(false);
    expect(service.isAuthenticated()).toBe(false);
  });

  it('logout clears the session', () => {
    service.login('Alejandro', 'secreta').subscribe();
    http
      .expectOne('http://api.test/api/v1/auth/login')
      .flush(null, { status: 204, statusText: 'No Content' });

    service.logout();

    expect(service.isAuthenticated()).toBe(false);
    expect(sessionStorage.getItem('panel-auth')).toBeNull();
  });
});
