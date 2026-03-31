import { Routes } from '@angular/router';
import { authGuard } from './core/guards/auth.guard';
import { adminGuard } from './core/guards/admin.guard';

/**
 * Application Routes — lazy-loaded for performance.
 *
 * Why lazy loading?
 * loadComponent() / loadChildren() defer loading the JS bundle for each feature
 * until the user navigates to it. Initial load only downloads the auth feature code.
 * Dashboard, admin, and story modules are fetched on demand.
 *
 * Guard layering:
 *   /dashboard/**  → authGuard (must be logged in)
 *   /admin/**      → adminGuard (must be ROLE_ADMIN — implies authGuard)
 *   /auth/**       → public (no guard)
 */
export const routes: Routes = [
  // Root redirect
  { path: '', redirectTo: '/dashboard', pathMatch: 'full' },

  // Auth routes (public)
  {
    path: 'auth',
    loadChildren: () =>
      import('./features/auth/auth.routes').then((m) => m.AUTH_ROUTES),
  },

  // Protected user routes
  {
    path: 'dashboard',
    canActivate: [authGuard],
    loadComponent: () =>
      import('./features/dashboard/dashboard.component').then(
        (m) => m.DashboardComponent
      ),
  },

  // Story generation
  {
    path: 'stories',
    canActivate: [authGuard],
    loadChildren: () =>
      import('./features/story/story.routes').then((m) => m.STORY_ROUTES),
  },

  // Video generation
  {
    path: 'videos',
    canActivate: [authGuard],
    loadChildren: () =>
      import('./features/video/video.routes').then((m) => m.VIDEO_ROUTES),
  },

  // Admin routes (ROLE_ADMIN only)
  {
    path: 'admin',
    canActivate: [adminGuard],
    loadChildren: () =>
      import('./features/admin/admin.routes').then((m) => m.ADMIN_ROUTES),
  },

  // 404 fallback
  {
    path: '**',
    loadComponent: () =>
      import('./shared/components/not-found/not-found.component').then(
        (m) => m.NotFoundComponent
      ),
  },
];
