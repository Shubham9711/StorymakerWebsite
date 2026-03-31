import { Component, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import {
  ReactiveFormsModule,
  FormBuilder,
  FormGroup,
  Validators,
} from '@angular/forms';
import { Router, RouterLink, ActivatedRoute } from '@angular/router';
import { AuthService } from '../../../core/services/auth.service';

/**
 * Login Component — handles user sign-in.
 *
 * Uses Angular Reactive Forms (not Template-driven) because:
 * - Validation logic lives in the component class, not the template (testable)
 * - FormGroup gives us typed access to individual controls and their error states
 * - We can programmatically reset, patch, or disable controls (e.g. on submit)
 *
 * The template will be in a separate .html file (see login.component.html).
 * All state is managed via signals — isLoading, errorMessage — which the
 * template reads reactively without any async pipes.
 */
@Component({
  selector: 'app-login',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterLink],
  templateUrl: './login.component.html',
})
export class LoginComponent {
  readonly isLoading = signal(false);
  readonly errorMessage = signal<string | null>(null);

  readonly loginForm: FormGroup;

  // Return URL — if the user was redirected here from a protected route, go back there after login
  private readonly returnUrl: string;

  constructor(
    private fb: FormBuilder,
    private authService: AuthService,
    private router: Router,
    private route: ActivatedRoute
  ) {
    // returnUrl is set by guards when redirecting unauthenticated users here.
    // Left empty so post-login redirect can be role-aware (see onSubmit).
    this.returnUrl = this.route.snapshot.queryParams['returnUrl'] ?? '';

    this.loginForm = this.fb.group({
      email: ['', [Validators.required, Validators.email]],
      password: ['', [Validators.required, Validators.minLength(8)]],
    });
  }

  get email() { return this.loginForm.get('email')!; }
  get password() { return this.loginForm.get('password')!; }

  onSubmit(): void {
    if (this.loginForm.invalid) {
      this.loginForm.markAllAsTouched(); // Show validation errors on untouched fields
      return;
    }

    this.isLoading.set(true);
    this.errorMessage.set(null);

    this.authService.login(this.loginForm.value).subscribe({
      next: () => {
        this.isLoading.set(false);
        // If a guard set a specific returnUrl, honour it.
        // Otherwise send admins to /admin and regular users to /dashboard.
        if (this.returnUrl) {
          this.router.navigateByUrl(this.returnUrl);
        } else if (this.authService.isAdmin()) {
          this.router.navigateByUrl('/admin');
        } else {
          this.router.navigateByUrl('/dashboard');
        }
      },
      error: (err) => {
        this.isLoading.set(false);
        // Extract the user-friendly message from the ProblemDetail response
        this.errorMessage.set(
          err.error?.detail || 'Login failed. Please try again.'
        );
      },
    });
  }
}
