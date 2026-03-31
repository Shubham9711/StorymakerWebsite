import { Component, signal, OnDestroy } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule, FormBuilder, FormGroup, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { Subscription } from 'rxjs';
import { StoryService } from '../../../core/services/story.service';
import { Story } from '../../../core/models/content.models';

/**
 * Story Creation Component — the primary user-facing AI feature.
 *
 * UX flow:
 * 1. User fills in prompt + genre → submits
 * 2. Component calls generate() → backend returns PENDING story immediately (202)
 * 3. Component starts pollUntilComplete() — shows a loading state with progress message
 * 4. Every 2s, the backend is polled → UI updates with current status
 * 5. On COMPLETED → navigate to story detail page
 * 6. On FAILED → show error inline, allow retry
 *
 * State management with Angular Signals:
 * - generatingStory: the current in-progress story object (null if not generating)
 * - statusMessage: descriptive text shown during the loading state
 * - errorMessage: set if generation fails
 *
 * OnDestroy: the polling subscription MUST be unsubscribed on component destruction
 * to prevent memory leaks. If the user navigates away mid-generation, the poll stops.
 * The generation continues on the server — they can come back to find it.
 */
@Component({
  selector: 'app-story-create',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterLink],
  templateUrl: './story-create.component.html',
})
export class StoryCreateComponent implements OnDestroy {

  readonly isSubmitting = signal(false);
  readonly generatingStory = signal<Story | null>(null);
  readonly statusMessage = signal<string>('');
  readonly errorMessage = signal<string | null>(null);

  readonly createForm: FormGroup;

  readonly genres = [
    { value: 'general',   label: 'General' },
    { value: 'fantasy',   label: 'Fantasy' },
    { value: 'sci-fi',    label: 'Sci-Fi' },
    { value: 'thriller',  label: 'Thriller' },
    { value: 'romance',   label: 'Romance' },
    { value: 'mystery',   label: 'Mystery' },
    { value: 'horror',    label: 'Horror' },
    { value: 'adventure', label: 'Adventure' },
  ];

  private pollSubscription: Subscription | null = null;

  constructor(
    private fb: FormBuilder,
    private storyService: StoryService,
    private router: Router
  ) {
    this.createForm = this.fb.group({
      prompt: [
        '',
        [
          Validators.required,
          Validators.minLength(10),
          Validators.maxLength(500),
        ],
      ],
      genre: ['general', Validators.required],
    });
  }

  get prompt() { return this.createForm.get('prompt')!; }
  get promptLength() { return this.prompt.value?.length ?? 0; }

  onSubmit(): void {
    if (this.createForm.invalid) {
      this.createForm.markAllAsTouched();
      return;
    }

    this.isSubmitting.set(true);
    this.errorMessage.set(null);
    this.statusMessage.set('Submitting your idea...');

    this.storyService.generate(this.createForm.value).subscribe({
      next: (story) => {
        // Backend returned 202 — generation has started
        this.isSubmitting.set(false);
        this.generatingStory.set(story);
        this.statusMessage.set('Generating your story — this takes about 10-15 seconds...');
        this.startPolling(story.id);
      },
      error: (err) => {
        this.isSubmitting.set(false);
        this.errorMessage.set(
          err.error?.detail || 'Failed to start generation. Please try again.'
        );
      },
    });
  }

  private startPolling(storyId: string): void {
    this.pollSubscription = this.storyService
      .pollUntilComplete(storyId)
      .subscribe({
        next: (story) => {
          this.generatingStory.set(story);

          if (story.status === 'PROCESSING') {
            this.statusMessage.set('The AI is writing your story...');
          } else if (story.status === 'COMPLETED') {
            this.statusMessage.set('Story complete! Redirecting...');
            // Brief pause so the user sees the success state, then navigate
            setTimeout(() => this.router.navigate(['/stories', story.id]), 800);
          } else if (story.status === 'FAILED') {
            this.generatingStory.set(null);
            this.errorMessage.set(
              story.errorMessage || 'Story generation failed. Please try again.'
            );
          }
        },
        error: (err) => {
          this.generatingStory.set(null);
          this.errorMessage.set('Lost connection while generating. Please check your stories.');
        },
      });
  }

  ngOnDestroy(): void {
    // Critical: stop polling if user navigates away mid-generation
    this.pollSubscription?.unsubscribe();
  }
}
