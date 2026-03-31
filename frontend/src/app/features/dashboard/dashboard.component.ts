import { Component, OnInit, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { AuthService } from '../../core/services/auth.service';
import { StoryService } from '../../core/services/story.service';
import { VideoService } from '../../core/services/video.service';
import { Story, Video } from '../../core/models/content.models';

/**
 * Dashboard Component — the user's home screen after login.
 *
 * Shows:
 * - Welcome message with username
 * - Quick-action cards (Create Story, Create Video)
 * - Recent stories (last 3)
 * - Recent videos (last 3)
 *
 * We load both stories and videos in parallel using forkJoin — no sequential
 * waiting. Both requests fire simultaneously, dashboard renders when both arrive.
 * Individual loading states per section so a slow video load doesn't block stories.
 */
@Component({
  selector: 'app-dashboard',
  standalone: true,
  imports: [CommonModule, RouterLink],
  templateUrl: './dashboard.component.html',
})
export class DashboardComponent implements OnInit {

  readonly currentUser = this.authService.currentUser;

  readonly recentStories = signal<Story[]>([]);
  readonly recentVideos = signal<Video[]>([]);
  readonly storiesLoading = signal(true);
  readonly videosLoading = signal(true);

  constructor(
    private authService: AuthService,
    private storyService: StoryService,
    private videoService: VideoService
  ) {}

  ngOnInit(): void {
    // Load stories and videos simultaneously — not sequentially
    this.storyService.getStories(0, 3).subscribe({
      next: (page) => {
        this.recentStories.set(page.content);
        this.storiesLoading.set(false);
      },
      error: () => this.storiesLoading.set(false),
    });

    this.videoService.getVideos(0, 3).subscribe({
      next: (page) => {
        this.recentVideos.set(page.content);
        this.videosLoading.set(false);
      },
      error: () => this.videosLoading.set(false),
    });
  }

  logout(): void {
    this.authService.logout();
  }
}
