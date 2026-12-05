import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, switchMap, throwError } from 'rxjs';
import { AuthService } from './auth.service';

const PUBLIC_AUTH_CALL = /\/auth\/(login|register|refresh)$/;

export const authInterceptor: HttpInterceptorFn = (request, next) => {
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
        switchMap(() => {
          const refreshed = auth.accessToken();
          return next(
            request.clone({
              setHeaders: refreshed ? { Authorization: `Bearer ${refreshed}` } : {},
            }),
          );
        }),
        catchError((refreshFailure: unknown) => {
          auth.clear();
          void router.navigateByUrl('/auth/login');
          return throwError(() => refreshFailure);
        }),
      );
    }),
  );
};
