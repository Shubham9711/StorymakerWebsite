import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from '../services/auth.service';

/**
 * Route guard — protects routes that require authentication.
 *
 * Applied to all routes except /auth/login and /auth/register.
 * If the user is not logged in, they are redirected to /auth/login.
 * The original URL is passed as a query param so they can be redirected
 * back after successful login.
 *
 * Why CanActivateFn (functional) vs class-based CanActivate?
 * Same reason as the functional interceptor — modern Angular 17 approach,
 * no boilerplate class, integrates cleanly with the provideRouter() API.
 */
export const authGuard: CanActivateFn = (route, state) => {
  const authService = inject(AuthService);
  const router = inject(Router);

  if (authService.isLoggedIn()) {
    return true;
  }

  // Redirect to login, preserving the intended destination
  router.navigate(['/auth/login'], {
    queryParams: { returnUrl: state.url },
  });
  return false;
};
