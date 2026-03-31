import { ApplicationConfig, provideZoneChangeDetection } from '@angular/core';
import { provideRouter, withComponentInputBinding } from '@angular/router';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { provideAnimationsAsync } from '@angular/platform-browser/animations/async';
import { routes } from './app.routes';
import { authInterceptor } from './core/interceptors/auth.interceptor';

/**
 * Application configuration — Angular 17 standalone app setup.
 *
 * Why standalone (not NgModule)?
 * Angular 17's standalone API is the recommended modern approach. No AppModule,
 * no forRoot() patterns. provideRouter(), provideHttpClient() replace RouterModule
 * and HttpClientModule with tree-shakable, functional providers.
 *
 * withInterceptors([authInterceptor]) registers our functional JWT interceptor.
 * withComponentInputBinding() allows route params to be injected as @Input() — cleaner.
 */
export const appConfig: ApplicationConfig = {
  providers: [
    provideZoneChangeDetection({ eventCoalescing: true }),
    provideRouter(routes, withComponentInputBinding()),
    provideHttpClient(withInterceptors([authInterceptor])),
    provideAnimationsAsync(),
  ],
};
