import {
  HttpInterceptorFn,
  HttpRequest,
  HttpHandlerFn,
  HttpErrorResponse,
} from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, switchMap, throwError, BehaviorSubject, filter, take } from 'rxjs';
import { AuthService } from '../services/auth.service';
import { AuthResponse } from '../models/auth.models';

/**
 * JWT Authentication HTTP Interceptor.
 *
 * Why a functional interceptor (HttpInterceptorFn) vs a class-based one?
 * Angular 17 functional interceptors are the modern approach — they're tree-shakable,
 * easier to test, and don't require an @Injectable class. They integrate directly
 * with provideHttpClient(withInterceptors([authInterceptor])).
 *
 * This interceptor does TWO things:
 *
 * 1. Token Injection: Attaches "Authorization: Bearer <token>" to every request
 *    that targets our own API (not external services).
 *
 * 2. Silent Token Refresh: When the API returns 401 Unauthorized, it tries to
 *    refresh the access token and automatically retries the failed request.
 *    This is invisible to the user — they never see a 401 or get logged out
 *    as long as the refresh token is valid.
 *
 * Race condition handling: Multiple concurrent requests can fail with 401 at the same time.
 * Without a lock, each would trigger its own refresh call (and all but one would fail).
 * The isRefreshing flag and refreshTokenSubject act as a mutex — only one refresh
 * happens, and all other pending requests wait for it to complete.
 */

// Module-scoped state for the refresh lock (not injectable — this is intentional)
let isRefreshing = false;
const refreshTokenSubject = new BehaviorSubject<string | null>(null);

export const authInterceptor: HttpInterceptorFn = (
  req: HttpRequest<unknown>,
  next: HttpHandlerFn
) => {
  const authService = inject(AuthService);

  // Don't attach tokens to auth endpoints (register, login, refresh)
  if (isAuthRequest(req.url)) {
    return next(req);
  }

  const token = authService.getAccessToken();

  // Add the JWT to the Authorization header
  const authenticatedReq = token ? addToken(req, token) : req;

  return next(authenticatedReq).pipe(
    catchError((error) => {
      if (error instanceof HttpErrorResponse && error.status === 401) {
        return handle401Error(req, next, authService);
      }
      return throwError(() => error);
    })
  );
};

/**
 * Handles 401 responses by refreshing the token and retrying.
 */
function handle401Error(
  req: HttpRequest<unknown>,
  next: HttpHandlerFn,
  authService: AuthService
) {
  if (!isRefreshing) {
    isRefreshing = true;
    refreshTokenSubject.next(null); // Block other requests while refreshing

    return authService.refreshToken().pipe(
      switchMap((response: AuthResponse) => {
        isRefreshing = false;
        refreshTokenSubject.next(response.accessToken); // Unblock waiting requests
        // Retry the original request with the new token
        return next(addToken(req, response.accessToken));
      }),
      catchError((error) => {
        isRefreshing = false;
        refreshTokenSubject.next(null);
        // authService.logout() is already called inside refreshToken() on error
        return throwError(() => error);
      })
    );
  } else {
    // Another refresh is in progress — wait for it and then retry with the new token
    return refreshTokenSubject.pipe(
      filter((token): token is string => token !== null),
      take(1),
      switchMap((token) => next(addToken(req, token)))
    );
  }
}

function addToken(
  req: HttpRequest<unknown>,
  token: string
): HttpRequest<unknown> {
  return req.clone({
    setHeaders: { Authorization: `Bearer ${token}` },
  });
}

function isAuthRequest(url: string): boolean {
  return url.includes('/auth/register') ||
         url.includes('/auth/login') ||
         url.includes('/auth/refresh');
}
