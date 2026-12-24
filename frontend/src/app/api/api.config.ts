import { InjectionToken } from '@angular/core';

const LOCAL_API = 'http://localhost:8080';
const PRODUCTION_API = 'https://tfg-telegram-crm.onrender.com';

function defaultApiUrl(): string {
  const hostname =
    typeof globalThis.location !== 'undefined' ? globalThis.location.hostname : '';
  return hostname === 'localhost' || hostname === '127.0.0.1'
    ? LOCAL_API
    : PRODUCTION_API;
}

export const API_BASE_URL = new InjectionToken<string>('API_BASE_URL', {
  providedIn: 'root',
  factory: defaultApiUrl,
});
