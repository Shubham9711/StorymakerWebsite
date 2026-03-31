import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable, interval, switchMap, takeWhile, startWith, tap } from 'rxjs';
import { environment } from '../../../environments/environment';
import {
  Page,
  Story,
  StoryGenerateRequest,
} from '../models/content.models';

/**
 * Story Service — wraps all story-related API calls.
 *
 * The pollUntilComplete() method is the key pattern for the dashboard UX.
 * After a user submits a generation request, the component calls this method
 * which automatically polls every 2 seconds until the story reaches a terminal
 * state (COMPLETED or FAILED). The component subscribes and updates the UI
 * reactively — no manual polling logic in the component.
 *
 * RxJS operators used:
 * - interval(2000): emits every 2 seconds
 * - startWith(0): emits immediately (first check without waiting 2s)
 * - switchMap: on each emission, cancel the previous HTTP call and make a new one
 * - takeWhile: stop polling when the story is in a terminal state
 * - tap: side effects (logging) without altering the stream
 */
@Injectable({ providedIn: 'root' })
export class StoryService {

  private readonly apiUrl = `${environment.apiBaseUrl}/stories`;

  constructor(private http: HttpClient) {}

  generate(request: StoryGenerateRequest): Observable<Story> {
    return this.http.post<Story>(`${this.apiUrl}/generate`, request);
  }

  getStories(page = 0, size = 10): Observable<Page<Story>> {
    const params = new HttpParams()
      .set('page', page.toString())
      .set('size', size.toString());
    return this.http.get<Page<Story>>(this.apiUrl, { params });
  }

  getStory(id: string): Observable<Story> {
    return this.http.get<Story>(`${this.apiUrl}/${id}`);
  }

  deleteStory(id: string): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/${id}`);
  }

  /**
   * Polls a story every 2 seconds until it reaches COMPLETED or FAILED.
   *
   * Usage in a component:
   *   this.storyService.pollUntilComplete(storyId).subscribe({
   *     next: (story) => this.story.set(story),
   *     complete: () => this.isPolling.set(false),
   *   });
   *
   * The stream completes automatically when the story is done —
   * no need to manually unsubscribe from the interval.
   */
  pollUntilComplete(storyId: string): Observable<Story> {
    return interval(2000).pipe(
      startWith(0),
      switchMap(() => this.getStory(storyId)),
      tap((story) => console.debug(`Story ${storyId} status: ${story.status}`)),
      takeWhile(
        (story) => story.status === 'PENDING' || story.status === 'PROCESSING',
        true  // 'true' = emit the last value (the terminal state) before completing
      )
    );
  }
}
