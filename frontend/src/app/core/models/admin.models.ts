/**
 * Admin-facing TypeScript models — mirror the Spring Boot Admin DTOs.
 * These are separate from content.models.ts because admin responses carry
 * owner metadata that regular user responses intentionally omit.
 */

import { GenerationStatus, Page } from './content.models';

export interface AdminUser {
  id: string;
  username: string;
  email: string;
  role: 'ROLE_USER' | 'ROLE_ADMIN';
  enabled: boolean;
  createdAt: string;
  updatedAt: string;
  storyCount: number;
  videoCount: number;
}

export interface PlatformStats {
  totalUsers: number;
  activeUsers: number;
  disabledUsers: number;
  totalStories: number;
  completedStories: number;
  failedStories: number;
  pendingStories: number;
  totalVideos: number;
  completedVideos: number;
  failedVideos: number;
  processingVideos: number;
}

export interface AdminStory {
  id: string;
  title: string | null;
  prompt: string;
  genre: string;
  status: GenerationStatus;
  modelUsed: string | null;
  tokenCount: number | null;
  errorMessage: string | null;
  createdAt: string;
  ownerId: string;
  ownerUsername: string;
  ownerEmail: string;
}

export interface AdminVideo {
  id: string;
  prompt: string;
  durationSecs: number;
  status: GenerationStatus;
  videoUrl: string | null;
  aiJobId: string | null;
  errorMessage: string | null;
  createdAt: string;
  ownerId: string;
  ownerUsername: string;
  ownerEmail: string;
}

export { Page };
