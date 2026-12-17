import { HttpErrorResponse } from '@angular/common/http';

export interface ApiError {
  status: number;
  message: string;
}

export function toApiError(error: HttpErrorResponse): ApiError {
  const detail = error.error?.detail;
  return {
    status: error.status,
    message:
      typeof detail === 'string' && detail.trim()
        ? detail
        : 'No se pudo completar la operación',
  };
}
