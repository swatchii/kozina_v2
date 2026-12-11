import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, switchMap, throwError } from 'rxjs';
import { AuthService } from './auth.service';

const PUBLIC_AUTH_CALL = /\/auth\/(login|register|refresh)$/;

export const authInterceptor: HttpInterceptorFn = (request, next) => {
  // Never send credentials to third-party image, video or analytics endpoints.
  if (!request.url.startsWith('/api/v1/') || request.url.startsWith('//')) return next(request);
  const auth = inject(AuthService);
  const router = inject(Router);
  const token = auth.accessToken();
  const isPublicAuthCall = PUBLIC_AUTH_CALL.test(request.url);

  const authorized =
    token && !isPublicAuthCall
      ? request.clone({ setHeaders: { Authorization: `Bearer ${token}` } })
      : request;

  return next(authorized).pipe(
    catchError((failure: HttpErrorResponse) => {
      if (failure.status !== 401 || !token || isPublicAuthCall) {
        return throwError(() => failure);
      }

      return auth.refresh().pipe(
        catchError((refreshFailure: unknown) => {
          auth.clear();
          void router.navigateByUrl('/auth/login');
          return throwError(() => refreshFailure);
        }),
        // A failed business request after refresh must not clear a valid session.
        switchMap(() =>
          next(request.clone({ setHeaders: { Authorization: `Bearer ${auth.accessToken()}` } })),
        ),
      );
    }),
  );
};
