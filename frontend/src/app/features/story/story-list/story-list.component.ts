import { Component, OnInit, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { StoryService } from '../../../core/services/story.service';
import { Page, Story } from '../../../core/models/content.models';

@Component({
  selector: 'app-story-list',
  standalone: true,
  imports: [CommonModule, RouterLink],
  templateUrl: './story-list.component.html',
})
export class StoryListComponent implements OnInit {

  readonly page = signal<Page<Story> | null>(null);
  readonly isLoading = signal(true);
  readonly currentPage = signal(0);

  constructor(private storyService: StoryService) {}

  ngOnInit(): void {
    this.loadPage(0);
  }

  loadPage(page: number): void {
    this.isLoading.set(true);
    this.storyService.getStories(page, 10).subscribe({
      next: (p) => {
        this.page.set(p);
        this.currentPage.set(page);
        this.isLoading.set(false);
      },
      error: () => this.isLoading.set(false),
    });
  }

  deleteStory(id: string): void {
    if (!confirm('Delete this story? This cannot be undone.')) return;
    this.storyService.deleteStory(id).subscribe(() => this.loadPage(this.currentPage()));
  }
}
