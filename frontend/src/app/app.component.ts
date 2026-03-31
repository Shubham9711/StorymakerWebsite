import { Component } from '@angular/core';
import { RouterOutlet } from '@angular/router';

/**
 * Root application component.
 *
 * This is intentionally minimal — it's just a shell that hosts the router outlet.
 * All real UI lives in feature components loaded lazily via the router.
 * No logic belongs here; it would be unreachable by feature-level unit tests.
 */
@Component({
  selector: 'app-root',
  standalone: true,
  imports: [RouterOutlet],
  template: `<router-outlet />`,
})
export class AppComponent {}
