import { Component, Input, OnInit, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { VideoService } from '../../../core/services/video.service';
import { Video } from '../../../core/models/content.models';

@Component({
  selector: 'app-video-detail',
  standalone: true,
  imports: [CommonModule, RouterLink],
  template: `
    <div class="min-h-screen bg-gray-50 py-8 px-4">
      <div class="max-w-3xl mx-auto">

        <!-- Breadcrumb -->
        <div class="flex items-center gap-3 mb-6">
          <a routerLink="/dashboard" class="text-sm text-gray-500 hover:text-gray-700">← Dashboard</a>
          <span class="text-gray-300">/</span>
          <a routerLink="/videos" class="text-sm text-primary-600 hover:underline">My Videos</a>
        </div>

        @if (isLoading()) {
          <div class="flex items-center justify-center py-20">
            <svg class="animate-spin h-8 w-8 text-primary-600" fill="none" viewBox="0 0 24 24">
              <circle class="opacity-25" cx="12" cy="12" r="10" stroke="currentColor" stroke-width="4"/>
              <path class="opacity-75" fill="currentColor" d="M4 12a8 8 0 018-8V0C5.373 0 0 5.373 0 12h4z"/>
            </svg>
          </div>
        } @else if (error()) {
          <div class="p-6 bg-red-50 border border-red-200 rounded-xl text-red-700 text-center">
            {{ error() }}
          </div>
        } @else if (video()) {
          <div class="bg-white rounded-2xl shadow-sm border border-gray-100 overflow-hidden">

            <!-- Video player area -->
            <div class="bg-gray-900 flex items-center justify-center" style="aspect-ratio:16/9;">
              @if (video()!.status === 'COMPLETED') {
                @if (video()!.videoUrl && !video()!.videoUrl!.includes('dummy_')) {
                  <video [src]="video()!.videoUrl!" controls autoplay class="w-full h-full object-contain"></video>
                } @else {
                  <div class="text-center text-gray-400 px-8">
                    <svg class="w-16 h-16 mx-auto mb-4 text-gray-600" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                      <path stroke-linecap="round" stroke-linejoin="round" stroke-width="1.5"
                        d="M15 10l4.553-2.276A1 1 0 0121 8.723v6.554a1 1 0 01-1.447.894L15 14M3 8a2 2 0 012-2h8a2 2 0 012 2v8a2 2 0 01-2 2H5a2 2 0 01-2-2V8z"/>
                    </svg>
                    <p class="text-base font-medium text-gray-300">Video Generated Successfully</p>
                    <p class="text-sm text-gray-500 mt-2">Connect a real AI model to enable video playback</p>
                  </div>
                }
              } @else if (video()!.status === 'FAILED') {
                <div class="text-center text-gray-400 px-8">
                  <svg class="w-16 h-16 mx-auto mb-4 text-red-500" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                    <path stroke-linecap="round" stroke-linejoin="round" stroke-width="1.5"
                      d="M12 9v2m0 4h.01M21 12a9 9 0 11-18 0 9 9 0 0118 0z"/>
                  </svg>
                  <p class="text-red-400">{{ video()!.errorMessage || 'Generation failed.' }}</p>
                </div>
              } @else {
                <div class="text-center text-gray-400">
                  <svg class="animate-spin w-10 h-10 mx-auto mb-3 text-accent-400" fill="none" viewBox="0 0 24 24">
                    <circle class="opacity-25" cx="12" cy="12" r="10" stroke="currentColor" stroke-width="4"/>
                    <path class="opacity-75" fill="currentColor" d="M4 12a8 8 0 018-8V0C5.373 0 0 5.373 0 12h4z"/>
                  </svg>
                  <p class="text-sm">Generating...</p>
                </div>
              }
            </div>

            <!-- Metadata -->
            <div class="p-6">
              <div class="flex items-center gap-2 mb-3">
                <span class="px-2.5 py-1 rounded-full text-xs font-medium"
                  [class]="{
                    'bg-green-100 text-green-700': video()!.status === 'COMPLETED',
                    'bg-yellow-100 text-yellow-700': video()!.status !== 'COMPLETED' && video()!.status !== 'FAILED',
                    'bg-red-100 text-red-700': video()!.status === 'FAILED'
                  }">{{ video()!.status }}</span>
                <span class="text-sm text-gray-400">{{ video()!.durationSecs }}s duration</span>
              </div>
              <p class="text-gray-800 font-medium">{{ video()!.prompt }}</p>
              <p class="text-gray-400 text-xs mt-3">Created {{ video()!.createdAt | date:'medium' }}</p>
            </div>
          </div>
        }

      </div>
    </div>
  `,
})
export class VideoDetailComponent implements OnInit {
  @Input() id!: string;

  readonly video = signal<Video | null>(null);
  readonly isLoading = signal(true);
  readonly error = signal<string | null>(null);

  constructor(private videoService: VideoService) {}

  ngOnInit(): void {
    this.videoService.getVideo(this.id).subscribe({
      next: (v) => { this.video.set(v); this.isLoading.set(false); },
      error: () => { this.error.set('Video not found.'); this.isLoading.set(false); },
    });
  }
}
