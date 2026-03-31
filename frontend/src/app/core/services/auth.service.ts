import { Injectable, signal, computed } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Router } from '@angular/router';
import { Observable, tap, catchError, throwError } from 'rxjs';
import { environment } from '../../../environments/environment';
import {
  AuthResponse,
  CurrentUser,
  LoginRequest,
  RegisterRequest,
  RefreshTokenRequest,
} from '../models/auth.models';

/**
 * Authentication Service — the single source of truth for auth state in the Angular app.
 *
 * Design decisions:
 *
 * 1. Angular Signals (not BehaviorSubject).
 *    Angular 17 introduces Signals as the reactive primitive. They are simpler to use
 *    (no subscribe/unsubscribe boilerplate), automatically tracked in templates, and
 *    have better performance than Observable-based change detection for state.
 *    currentUser$ is a computed signal — it reads currentUserSignal() automatically.
 *
 * 2. localStorage for token persistence.
 *    Tokens survive page refreshes. The trade-off vs HttpOnly cookies:
 *    - localStorage: XSS-vulnerable but simpler to implement. Acceptable for a learning
 *      platform. For banking/medical apps, use HttpOnly cookies + CSRF tokens.
 *    - We mitigate XSS risk via Content Security Policy headers (set in Nginx config).
 *
 * 3. Token refresh is handled by the HTTP Interceptor (not here).
 *    This service provides the storage and access methods. The interceptor handles
 *    the automatic refresh-on-401 flow, keeping concerns separated.
 */
@Injectable({ providedIn: 'root' })
export class AuthService {

  private readonly STORAGE_KEY = 'storymaker_user';
  private readonly apiUrl = `${environment.apiBaseUrl}/auth`;

  // Signal holding the current authenticated user (null if not logged in)
  private readonly currentUserSignal = signal<CurrentUser | null>(
    this.loadFromStorage()
  );

  // Public read-only computed values — components subscribe to these
  readonly currentUser = this.currentUserSignal.asReadonly();
  readonly isLoggedIn = computed(() => this.currentUserSignal() !== null);
  readonly isAdmin = computed(
    () => this.currentUserSignal()?.role === 'ROLE_ADMIN'
  );

  constructor(
    private http: HttpClient,
    private router: Router
  ) {}

  // =========================================================================
  // Auth operations
  // =========================================================================

  register(request: RegisterRequest): Observable<AuthResponse> {
    return this.http
      .post<AuthResponse>(`${this.apiUrl}/register`, request)
      .pipe(tap((response) => this.handleAuthSuccess(response)));
  }

  login(request: LoginRequest): Observable<AuthResponse> {
    return this.http
      .post<AuthResponse>(`${this.apiUrl}/login`, request)
      .pipe(tap((response) => this.handleAuthSuccess(response)));
  }

  /**
   * Called by the HTTP interceptor to silently refresh the access token.
   * Returns the full AuthResponse so the interceptor can retry the original request.
   */
  refreshToken(): Observable<AuthResponse> {
    const user = this.currentUserSignal();
    if (!user) {
      return throwError(() => new Error('No refresh token available.'));
    }

    const request: RefreshTokenRequest = { refreshToken: user.refreshToken };
    return this.http
      .post<AuthResponse>(`${this.apiUrl}/refresh`, request)
      .pipe(
        tap((response) => this.handleAuthSuccess(response)),
        catchError((error) => {
          // Refresh failed (token expired or revoked) — log out completely
          this.logout();
          return throwError(() => error);
        })
      );
  }

  logout(): void {
    this.currentUserSignal.set(null);
    localStorage.removeItem(this.STORAGE_KEY);
    this.router.navigate(['/auth/login']);
  }

  // =========================================================================
  // Token access (used by the HTTP interceptor)
  // =========================================================================

  getAccessToken(): string | null {
    return this.currentUserSignal()?.accessToken ?? null;
  }

  isAccessTokenExpired(): boolean {
    const user = this.currentUserSignal();
    if (!user) return true;
    // Add 10s buffer to avoid race conditions at the moment of expiry
    return Date.now() >= user.expiresAt - 10_000;
  }

  // =========================================================================
  // Private helpers
  // =========================================================================

  private handleAuthSuccess(response: AuthResponse): void {
    const user: CurrentUser = {
      userId: response.userId,
      username: response.username,
      email: response.email,
      role: response.role,
      accessToken: response.accessToken,
      refreshToken: response.refreshToken,
      // expiresIn is in seconds — convert to absolute Unix timestamp (ms)
      expiresAt: Date.now() + response.expiresIn * 1000,
    };

    this.currentUserSignal.set(user);
    localStorage.setItem(this.STORAGE_KEY, JSON.stringify(user));
  }

  private loadFromStorage(): CurrentUser | null {
    try {
      const stored = localStorage.getItem(this.STORAGE_KEY);
      if (!stored) return null;

      const user: CurrentUser = JSON.parse(stored);

      // Don't restore an expired session — force re-login
      if (Date.now() >= user.expiresAt) {
        localStorage.removeItem(this.STORAGE_KEY);
        return null;
      }

      return user;
    } catch {
      // Corrupted storage — clear it and start fresh
      localStorage.removeItem(this.STORAGE_KEY);
      return null;
    }
  }
}
