import { Component, OnInit, signal, computed } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { AdminService } from '../../../core/services/admin.service';
import { AuthService } from '../../../core/services/auth.service';
import {
  AdminStory,
  AdminUser,
  AdminVideo,
  Page,
  PlatformStats,
} from '../../../core/models/admin.models';

type AdminTab = 'overview' | 'users' | 'stories' | 'videos';

/**
 * Admin Dashboard Component — single-page admin panel with four tabs.
 *
 * Tab structure:
 *   Overview  — Stats cards: user counts, story/video counts by status
 *   Users     — Paginated user table with disable/enable/delete actions
 *   Stories   — All platform stories with owner info and delete action
 *   Videos    — All platform videos with owner info and delete action
 *
 * Why a single component (not separate route per tab)?
 * The admin panel is used occasionally by a small number of admins.
 * A tabbed SPA gives instant switching without route transitions or loading
 * states per tab. Data for each tab is loaded lazily — only fetched when
 * the tab is first activated, then cached in signals.
 *
 * All destructive actions (disable, delete) require explicit confirm().
 * This is a simple but effective UX safeguard against accidental clicks.
 */
@Component({
  selector: 'app-admin-dashboard',
  standalone: true,
  imports: [CommonModule, RouterLink],
  templateUrl: './admin-dashboard.component.html',
})
export class AdminDashboardComponent implements OnInit {

  readonly currentUser = this.authService.currentUser;
  readonly activeTab = signal<AdminTab>('overview');

  // --- Overview tab ---
  readonly stats = signal<PlatformStats | null>(null);
  readonly statsLoading = signal(true);

  // --- Users tab ---
  readonly usersPage = signal<Page<AdminUser> | null>(null);
  readonly usersLoading = signal(false);
  readonly usersCurrentPage = signal(0);
  readonly usersLoaded = signal(false);

  // --- Stories tab ---
  readonly storiesPage = signal<Page<AdminStory> | null>(null);
  readonly storiesLoading = signal(false);
  readonly storiesCurrentPage = signal(0);
  readonly storiesLoaded = signal(false);

  // --- Videos tab ---
  readonly videosPage = signal<Page<AdminVideo> | null>(null);
  readonly videosLoading = signal(false);
  readonly videosCurrentPage = signal(0);
  readonly videosLoaded = signal(false);

  // Derived stats for the UI — avoids template arithmetic
  readonly userSuccessRate = computed(() => {
    const s = this.stats();
    if (!s || s.totalUsers === 0) return 0;
    return Math.round((s.activeUsers / s.totalUsers) * 100);
  });

  readonly storySuccessRate = computed(() => {
    const s = this.stats();
    if (!s || s.totalStories === 0) return 0;
    return Math.round((s.completedStories / s.totalStories) * 100);
  });

  constructor(
    private adminService: AdminService,
    private authService: AuthService
  ) {}

  ngOnInit(): void {
    this.loadStats();
  }

  // =========================================================================
  // Tab navigation
  // =========================================================================

  setTab(tab: string): void {
    this.activeTab.set(tab as AdminTab);
    // Lazy load each tab's data on first visit
    if (tab === 'users' && !this.usersLoaded()) this.loadUsers(0);
    if (tab === 'stories' && !this.storiesLoaded()) this.loadStories(0);
    if (tab === 'videos' && !this.videosLoaded()) this.loadVideos(0);
  }

  // =========================================================================
  // Data loading
  // =========================================================================

  private loadStats(): void {
    this.statsLoading.set(true);
    this.adminService.getStats().subscribe({
      next: (s) => { this.stats.set(s); this.statsLoading.set(false); },
      error: () => this.statsLoading.set(false),
    });
  }

  loadUsers(page: number): void {
    this.usersLoading.set(true);
    this.adminService.getUsers(page).subscribe({
      next: (p) => {
        this.usersPage.set(p);
        this.usersCurrentPage.set(page);
        this.usersLoading.set(false);
        this.usersLoaded.set(true);
      },
      error: () => this.usersLoading.set(false),
    });
  }

  loadStories(page: number): void {
    this.storiesLoading.set(true);
    this.adminService.getStories(page).subscribe({
      next: (p) => {
        this.storiesPage.set(p);
        this.storiesCurrentPage.set(page);
        this.storiesLoading.set(false);
        this.storiesLoaded.set(true);
      },
      error: () => this.storiesLoading.set(false),
    });
  }

  loadVideos(page: number): void {
    this.videosLoading.set(true);
    this.adminService.getVideos(page).subscribe({
      next: (p) => {
        this.videosPage.set(p);
        this.videosCurrentPage.set(page);
        this.videosLoading.set(false);
        this.videosLoaded.set(true);
      },
      error: () => this.videosLoading.set(false),
    });
  }

  // =========================================================================
  // User actions
  // =========================================================================

  toggleUserEnabled(user: AdminUser): void {
    const action = user.enabled ? 'disable' : 're-enable';
    if (!confirm(`Are you sure you want to ${action} user "${user.username}"?`)) return;

    const request$ = user.enabled
      ? this.adminService.disableUser(user.id)
      : this.adminService.enableUser(user.id);

    request$.subscribe({
      next: (updated) => {
        // Update the user in the list in-place — no full reload needed
        const page = this.usersPage();
        if (page) {
          const updatedContent = page.content.map((u) =>
            u.id === updated.id ? updated : u
          );
          this.usersPage.set({ ...page, content: updatedContent });
        }
      },
    });
  }

  deleteUser(user: AdminUser): void {
    if (
      !confirm(
        `PERMANENTLY DELETE user "${user.username}" and ALL their content?\n\nThis cannot be undone.`
      )
    )
      return;

    this.adminService.deleteUser(user.id).subscribe({
      next: () => this.loadUsers(this.usersCurrentPage()),
    });
  }

  // =========================================================================
  // Content moderation actions
  // =========================================================================

  deleteStory(story: AdminStory): void {
    if (!confirm(`Delete story "${story.title || story.prompt.substring(0, 40)}"?\n\nOwner: ${story.ownerUsername}`))
      return;

    this.adminService.deleteStory(story.id).subscribe({
      next: () => this.loadStories(this.storiesCurrentPage()),
    });
  }

  deleteVideo(video: AdminVideo): void {
    if (!confirm(`Delete video for user "${video.ownerUsername}"?\n\nPrompt: "${video.prompt.substring(0, 60)}"`))
      return;

    this.adminService.deleteVideo(video.id).subscribe({
      next: () => this.loadVideos(this.videosCurrentPage()),
    });
  }

  logout(): void {
    this.authService.logout();
  }
}
