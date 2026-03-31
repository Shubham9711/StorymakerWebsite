import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable, interval, switchMap, takeWhile, startWith } from 'rxjs';
import { environment } from '../../../environments/environment';
import { Page, Video, VideoGenerateRequest } from '../models/content.models';

/**
 * Video Service — identical polling pattern to StoryService.
 * Video jobs typically take longer, so we could increase the poll interval here
 * (e.g. interval(5000)) without changing any component code.
 */
@Injectable({ providedIn: 'root' })
export class VideoService {

  private readonly apiUrl = `${environment.apiBaseUrl}/videos`;

  constructor(private http: HttpClient) {}

  generate(request: VideoGenerateRequest): Observable<Video> {
    return this.http.post<Video>(`${this.apiUrl}/generate`, request);
  }

  getVideos(page = 0, size = 10): Observable<Page<Video>> {
    const params = new HttpParams()
      .set('page', page.toString())
      .set('size', size.toString());
    return this.http.get<Page<Video>>(this.apiUrl, { params });
  }

  getVideo(id: string): Observable<Video> {
    return this.http.get<Video>(`${this.apiUrl}/${id}`);
  }

  deleteVideo(id: string): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/${id}`);
  }

  /**
   * Polls video status every 5 seconds — video takes longer than text generation.
   */
  pollUntilComplete(videoId: string): Observable<Video> {
    return interval(5000).pipe(
      startWith(0),
      switchMap(() => this.getVideo(videoId)),
      takeWhile(
        (video) => video.status === 'PENDING' || video.status === 'PROCESSING',
        true
      )
    );
  }
}
