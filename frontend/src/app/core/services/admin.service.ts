import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import {
  AdminStory,
  AdminUser,
  AdminVideo,
  Page,
  PlatformStats,
} from '../models/admin.models';

/**
 * Admin Angular Service — wraps all /api/v1/admin/** calls.
 *
 * The JWT interceptor automatically adds the Bearer token to every request,
 * so we don't handle auth here. The backend will return 403 if the token's
 * role is not ROLE_ADMIN — the Angular admin guard prevents navigation to
 * the admin route in the first place, so this case should not arise in normal use.
 */
@Injectable({ providedIn: 'root' })
export class AdminService {

  private readonly apiUrl = `${environment.apiBaseUrl}/admin`;

  constructor(private http: HttpClient) {}

  // Stats
  getStats(): Observable<PlatformStats> {
    return this.http.get<PlatformStats>(`${this.apiUrl}/stats`);
  }

  // Users
  getUsers(page = 0, size = 20): Observable<Page<AdminUser>> {
    const params = new HttpParams()
      .set('page', page)
      .set('size', size);
    return this.http.get<Page<AdminUser>>(`${this.apiUrl}/users`, { params });
  }

  disableUser(userId: string): Observable<AdminUser> {
    return this.http.patch<AdminUser>(`${this.apiUrl}/users/${userId}/disable`, {});
  }

  enableUser(userId: string): Observable<AdminUser> {
    return this.http.patch<AdminUser>(`${this.apiUrl}/users/${userId}/enable`, {});
  }

  deleteUser(userId: string): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/users/${userId}`);
  }

  // Content
  getStories(page = 0, size = 20): Observable<Page<AdminStory>> {
    const params = new HttpParams().set('page', page).set('size', size);
    return this.http.get<Page<AdminStory>>(`${this.apiUrl}/stories`, { params });
  }

  deleteStory(storyId: string): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/stories/${storyId}`);
  }

  getVideos(page = 0, size = 20): Observable<Page<AdminVideo>> {
    const params = new HttpParams().set('page', page).set('size', size);
    return this.http.get<Page<AdminVideo>>(`${this.apiUrl}/videos`, { params });
  }

  deleteVideo(videoId: string): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/videos/${videoId}`);
  }
}
