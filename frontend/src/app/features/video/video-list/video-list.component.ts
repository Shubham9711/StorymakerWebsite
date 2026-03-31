import { Component, OnInit, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { VideoService } from '../../../core/services/video.service';
import { Page, Video } from '../../../core/models/content.models';

@Component({
  selector: 'app-video-list',
  standalone: true,
  imports: [CommonModule, RouterLink],
  template: `
    <div class="min-h-screen bg-gray-50 py-8 px-4">
      <div class="max-w-4xl mx-auto">
        <a routerLink="/dashboard" class="text-sm text-gray-500 hover:text-gray-700 mb-6 inline-block">
          ← Dashboard
        </a>
        <div class="flex items-center justify-between mb-8">
          <h1 class="text-3xl font-display font-bold text-gray-900">My Videos</h1>
          <a routerLink="/videos/create"
            class="px-5 py-2.5 bg-accent-500 hover:bg-accent-600 text-white text-sm font-semibold rounded-xl transition-colors">
            + New Video
          </a>
        </div>

        @if (isLoading()) {
          <div class="flex justify-center py-20">
            <svg class="animate-spin h-8 w-8 text-primary-600" fill="none" viewBox="0 0 24 24">
              <circle class="opacity-25" cx="12" cy="12" r="10" stroke="currentColor" stroke-width="4"/>
              <path class="opacity-75" fill="currentColor" d="M4 12a8 8 0 018-8V0C5.373 0 0 5.373 0 12h4z"/>
            </svg>
          </div>
        }

        @else if (page()?.content?.length === 0) {
          <div class="text-center py-20 bg-white rounded-2xl border border-gray-100">
            <p class="text-gray-500 mb-4">No videos generated yet.</p>
            <a routerLink="/videos/create" class="px-5 py-2.5 bg-accent-500 text-white text-sm font-semibold rounded-xl hover:bg-accent-600 transition-colors">
              Generate Your First Video
            </a>
          </div>
        }

        @else {
          <div class="space-y-4">
            @for (video of page()?.content; track video.id) {
              <div class="bg-white rounded-2xl border border-gray-100 shadow-sm overflow-hidden hover:shadow-md transition-shadow cursor-pointer"
                [routerLink]="['/videos', video.id]">

                <!-- Video player area for completed videos -->
                @if (video.status === 'COMPLETED') {
                  <div class="bg-gray-900 flex items-center justify-center" style="aspect-ratio:16/9; max-height:280px;">
                    @if (video.videoUrl && !video.videoUrl.includes('dummy_')) {
                      <video [src]="video.videoUrl" controls class="w-full h-full object-contain"></video>
                    } @else {
                      <!-- Dummy mode placeholder -->
                      <div class="text-center text-gray-400 px-6">
                        <svg class="w-12 h-12 mx-auto mb-3 text-gray-600" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                          <path stroke-linecap="round" stroke-linejoin="round" stroke-width="1.5"
                            d="M15 10l4.553-2.276A1 1 0 0121 8.723v6.554a1 1 0 01-1.447.894L15 14M3 8a2 2 0 012-2h8a2 2 0 012 2v8a2 2 0 01-2 2H5a2 2 0 01-2-2V8z"/>
                        </svg>
                        <p class="text-sm font-medium text-gray-300">Video Generated</p>
                        <p class="text-xs text-gray-500 mt-1">Connect a real AI model to enable playback</p>
                      </div>
                    }
                  </div>
                }

                <!-- Card info row -->
                <div class="p-5 flex items-start justify-between gap-4">
                  <div class="flex-1">
                    <div class="flex items-center gap-2 mb-1">
                      <span class="px-2 py-0.5 rounded-full text-xs font-medium"
                        [class]="{
                          'bg-green-100 text-green-700': video.status === 'COMPLETED',
                          'bg-yellow-100 text-yellow-700': video.status !== 'COMPLETED' && video.status !== 'FAILED',
                          'bg-red-100 text-red-700': video.status === 'FAILED'
                        }">{{ video.status }}</span>
                      <span class="text-xs text-gray-400">{{ video.durationSecs }}s</span>
                    </div>
                    <p class="text-sm text-gray-700 line-clamp-2">{{ video.prompt }}</p>
                    <p class="text-gray-400 text-xs mt-1">{{ video.createdAt | date:'medium' }}</p>
                    @if (video.status === 'FAILED' && video.errorMessage) {
                      <p class="text-red-500 text-xs mt-1">{{ video.errorMessage }}</p>
                    }
                  </div>
                  <button (click)="deleteVideo(video.id)"
                    class="p-1.5 text-gray-400 hover:text-red-500 hover:bg-red-50 rounded-lg transition-colors flex-shrink-0">
                    <svg class="w-4 h-4" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                      <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2"
                        d="M19 7l-.867 12.142A2 2 0 0116.138 21H7.862a2 2 0 01-1.995-1.858L5 7m5 4v6m4-6v6m1-10V4a1 1 0 00-1-1h-4a1 1 0 00-1 1v3M4 7h16"/>
                    </svg>
                  </button>
                </div>
              </div>
            }
          </div>
        }
      </div>
    </div>
  `,
})
export class VideoListComponent implements OnInit {
  readonly page = signal<Page<Video> | null>(null);
  readonly isLoading = signal(true);
  readonly currentPage = signal(0);

  constructor(private videoService: VideoService) {}

  ngOnInit(): void { this.loadPage(0); }

  loadPage(page: number): void {
    this.isLoading.set(true);
    this.videoService.getVideos(page, 10).subscribe({
      next: (p) => { this.page.set(p); this.currentPage.set(page); this.isLoading.set(false); },
      error: () => this.isLoading.set(false),
    });
  }

  deleteVideo(id: string): void {
    if (!confirm('Delete this video? This cannot be undone.')) return;
    this.videoService.deleteVideo(id).subscribe(() => this.loadPage(this.currentPage()));
  }
}
