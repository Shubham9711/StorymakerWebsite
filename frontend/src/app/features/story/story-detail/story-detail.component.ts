import { Component, OnInit, signal, Input } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { StoryService } from '../../../core/services/story.service';
import { Story } from '../../../core/models/content.models';

/**
 * Story Detail Component — displays a completed (or failed) story.
 *
 * @Input() id — the route param injected directly via withComponentInputBinding()
 * set in app.config.ts. No ActivatedRoute.snapshot needed — cleaner.
 */
@Component({
  selector: 'app-story-detail',
  standalone: true,
  imports: [CommonModule, RouterLink],
  templateUrl: './story-detail.component.html',
})
export class StoryDetailComponent implements OnInit {

  @Input() id!: string;   // Injected from route param /stories/:id

  readonly story = signal<Story | null>(null);
  readonly isLoading = signal(true);
  readonly error = signal<string | null>(null);

  constructor(private storyService: StoryService) {}

  ngOnInit(): void {
    this.storyService.getStory(this.id).subscribe({
      next: (story) => {
        this.story.set(story);
        this.isLoading.set(false);
      },
      error: () => {
        this.error.set('Story not found or you do not have access to it.');
        this.isLoading.set(false);
      },
    });
  }
}
