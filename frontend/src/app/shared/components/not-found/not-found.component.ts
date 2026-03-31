import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';

@Component({
  selector: 'app-not-found',
  standalone: true,
  imports: [RouterLink],
  template: `
    <div class="min-h-screen bg-gray-50 flex items-center justify-center p-4">
      <div class="text-center">
        <h1 class="text-6xl font-display font-bold text-gray-200 mb-4">404</h1>
        <h2 class="text-2xl font-semibold text-gray-700 mb-2">Page not found</h2>
        <p class="text-gray-500 mb-8">The page you're looking for doesn't exist.</p>
        <a routerLink="/dashboard"
          class="px-6 py-3 bg-primary-600 text-white font-semibold rounded-xl hover:bg-primary-700 transition-colors">
          Back to Dashboard
        </a>
      </div>
    </div>
  `,
})
export class NotFoundComponent {}
