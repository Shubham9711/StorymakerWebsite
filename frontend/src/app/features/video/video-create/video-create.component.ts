import { Component, signal, OnDestroy } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule, FormBuilder, Validators } from '@angular/forms';
import { RouterLink, Router } from '@angular/router';
import { Subscription } from 'rxjs';
import { VideoService } from '../../../core/services/video.service';
import { Video } from '../../../core/models/content.models';

/**
 * Video creation component — mirrors the StoryCreateComponent pattern.
 * Shows a duration slider and polls for job completion.
 */
@Component({
  selector: 'app-video-create',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterLink],
  template: `
    <div class="min-h-screen bg-gray-50 py-8 px-4">
      <div class="max-w-2xl mx-auto">
        <div class="mb-8">
          <div class="flex items-center gap-3 mb-2">
            <a routerLink="/dashboard" class="text-sm text-gray-500 hover:text-gray-700">← Dashboard</a>
            <span class="text-gray-300">/</span>
            <a routerLink="/videos" class="text-sm text-primary-600 hover:underline">My Videos</a>
          </div>
          <h1 class="text-3xl font-display font-bold text-gray-900">Generate a Video</h1>
          <p class="text-gray-500 mt-1">Describe a scene and AI will create a short video clip.</p>
        </div>

        <!-- Completed state -->
        @if (completedVideo()) {
          <div class="bg-white rounded-2xl shadow-sm border border-gray-100 p-10 text-center">
            <div class="w-16 h-16 bg-green-100 rounded-full flex items-center justify-center mx-auto mb-6">
              <svg class="w-8 h-8 text-green-600" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M5 13l4 4L19 7"/>
              </svg>
            </div>
            <h2 class="text-xl font-semibold text-gray-800 mb-2">Video Ready!</h2>
            <p class="text-gray-500 text-sm mb-8 italic">{{ completedVideo()?.prompt }}</p>
            <div class="flex flex-col sm:flex-row gap-3 justify-center">
              <a routerLink="/dashboard"
                class="px-6 py-2.5 border border-gray-300 text-gray-700 text-sm font-medium rounded-xl hover:bg-gray-50 transition-colors">
                ← Dashboard
              </a>
              <a routerLink="/videos"
                class="px-6 py-2.5 bg-accent-500 hover:bg-accent-600 text-white text-sm font-semibold rounded-xl transition-colors">
                View My Videos
              </a>
              <button (click)="resetForm()"
                class="px-6 py-2.5 border border-gray-300 text-gray-700 text-sm font-medium rounded-xl hover:bg-gray-50 transition-colors">
                Generate Another
              </button>
            </div>
          </div>
        } @else if (generatingVideo()) {
        <!-- Generating state -->
          <div class="bg-white rounded-2xl shadow-sm border border-gray-100 p-10 text-center">
            <div class="flex justify-center mb-6">
              <div class="w-16 h-16 rounded-full border-4 border-accent-100 border-t-accent-500 animate-spin"></div>
            </div>
            <h2 class="text-xl font-semibold text-gray-800 mb-2">{{ statusMessage() }}</h2>
            <p class="text-gray-500 text-sm italic">{{ generatingVideo()?.prompt }}</p>
            <div class="mt-4 inline-flex items-center gap-2 px-3 py-1 bg-accent-100 text-accent-700 rounded-full text-xs font-medium">
              <span class="w-1.5 h-1.5 bg-accent-500 rounded-full animate-pulse"></span>
              {{ generatingVideo()?.status }}
            </div>
          </div>
        } @else {
        <!-- Form state -->
          @if (errorMessage()) {
            <div class="mb-6 p-4 bg-red-50 border border-red-200 rounded-xl text-sm text-red-700">{{ errorMessage() }}</div>
          }

          <div class="bg-white rounded-2xl shadow-sm border border-gray-100 p-8">
            <form [formGroup]="form" (ngSubmit)="onSubmit()" novalidate>

              <div class="mb-6">
                <label class="block text-sm font-medium text-gray-700 mb-2">Scene Description</label>
                <textarea formControlName="prompt" rows="3" placeholder="e.g. A dragon soaring over snow-capped mountains at golden hour..."
                  class="w-full px-4 py-3 border border-gray-300 rounded-xl text-sm resize-none focus:outline-none focus:ring-2 focus:ring-accent-500"></textarea>
                <div class="flex justify-end mt-1">
                  <span class="text-xs text-gray-400">{{ form.get('prompt')?.value?.length ?? 0 }}/300</span>
                </div>
              </div>

              <div class="mb-8">
                <label class="block text-sm font-medium text-gray-700 mb-2">
                  Duration: <span class="text-accent-600 font-semibold">{{ form.get('durationSeconds')?.value }}s</span>
                </label>
                <input type="range" formControlName="durationSeconds" min="2" max="10" step="1"
                  class="w-full accent-accent-500" />
                <div class="flex justify-between text-xs text-gray-400 mt-1">
                  <span>2s (faster)</span><span>10s (slower)</span>
                </div>
              </div>

              <button type="submit" [disabled]="isSubmitting()"
                class="w-full py-3.5 bg-accent-500 hover:bg-accent-600 disabled:opacity-60 text-white font-semibold rounded-xl transition-colors flex items-center justify-center gap-2">
                @if (isSubmitting()) {
                  <svg class="animate-spin h-5 w-5" fill="none" viewBox="0 0 24 24">
                    <circle class="opacity-25" cx="12" cy="12" r="10" stroke="currentColor" stroke-width="4"/>
                    <path class="opacity-75" fill="currentColor" d="M4 12a8 8 0 018-8V0C5.373 0 0 5.373 0 12h4z"/>
                  </svg>
                  Starting generation...
                } @else {
                  Generate Video
                }
              </button>
            </form>
          </div>
        }
      </div>
    </div>
  `,
})
export class VideoCreateComponent implements OnDestroy {

  readonly isSubmitting = signal(false);
  readonly generatingVideo = signal<Video | null>(null);
  readonly completedVideo = signal<Video | null>(null);
  readonly statusMessage = signal('');
  readonly errorMessage = signal<string | null>(null);

  readonly form = this.fb.group({
    prompt: ['', [Validators.required, Validators.minLength(10), Validators.maxLength(300)]],
    durationSeconds: [4, [Validators.min(2), Validators.max(10)]],
  });

  private pollSub: Subscription | null = null;

  constructor(private fb: FormBuilder, private videoService: VideoService, private router: Router) {}

  onSubmit(): void {
    if (this.form.invalid) { this.form.markAllAsTouched(); return; }

    this.isSubmitting.set(true);
    this.errorMessage.set(null);
    this.completedVideo.set(null);

    this.videoService.generate(this.form.value as any).subscribe({
      next: (video) => {
        this.isSubmitting.set(false);
        this.generatingVideo.set(video);
        this.statusMessage.set('Video generation started — this takes 30–60 seconds...');

        this.pollSub = this.videoService.pollUntilComplete(video.id).subscribe({
          next: (v) => {
            if (v.status === 'COMPLETED') {
              // Clear spinner, show success state
              this.generatingVideo.set(null);
              this.completedVideo.set(v);
            } else if (v.status === 'FAILED') {
              this.generatingVideo.set(null);
              this.errorMessage.set(v.errorMessage || 'Generation failed. Please try again.');
            } else {
              this.generatingVideo.set(v);
              this.statusMessage.set('Generating your video — hang tight...');
            }
          },
        });
      },
      error: (err) => {
        this.isSubmitting.set(false);
        this.errorMessage.set(err.error?.detail || 'Failed to start video generation.');
      },
    });
  }

  resetForm(): void {
    this.completedVideo.set(null);
    this.errorMessage.set(null);
    this.form.reset({ durationSeconds: 4 });
  }

  ngOnDestroy(): void { this.pollSub?.unsubscribe(); }
}
