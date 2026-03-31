import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from '../services/auth.service';

/**
 * Admin Route Guard — protects routes that require ROLE_ADMIN.
 *
 * Note: This is a FRONTEND guard — it prevents navigation for UX purposes.
 * It is NOT a security control. The real security enforcement is:
 *   1. Spring Boot SecurityConfig: .requestMatchers("/api/v1/admin/**").hasRole("ADMIN")
 *   2. @PreAuthorize("hasRole('ADMIN')") on service methods
 *
 * Even if someone bypasses this guard (e.g. by modifying the JS bundle),
 * the backend will reject their API calls with 403 Forbidden.
 * Frontend guards = UX. Backend authorization = security.
 */
export const adminGuard: CanActivateFn = (route, state) => {
  const authService = inject(AuthService);
  const router = inject(Router);

  if (authService.isLoggedIn() && authService.isAdmin()) {
    return true;
  }

  if (!authService.isLoggedIn()) {
    router.navigate(['/auth/login'], {
      queryParams: { returnUrl: state.url },
    });
  } else {
    // Logged in but not admin — redirect to dashboard with a clear message
    router.navigate(['/dashboard'], {
      queryParams: { error: 'access_denied' },
    });
  }

  return false;
};
