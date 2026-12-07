import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { AuthService } from './auth.service';
import { PARCEL_API_BASE_URL } from './parcel-api.config';

export const authInterceptor: HttpInterceptorFn = (request, next) => {
  const token = inject(AuthService).accessToken();
  const isParcelApi = request.url.startsWith(PARCEL_API_BASE_URL) || request.url.startsWith('http://localhost:8082/api/v1');
  if (!token || !isParcelApi) return next(request);
  return next(request.clone({ setHeaders: { Authorization: `Bearer ${token}` } }));
};
