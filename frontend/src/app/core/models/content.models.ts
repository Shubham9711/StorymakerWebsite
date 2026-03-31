/**
 * TypeScript models for Story and Video resources.
 * Mirror the Spring Boot StoryResponse and VideoResponse DTOs exactly.
 */

export type GenerationStatus = 'PENDING' | 'PROCESSING' | 'COMPLETED' | 'FAILED';

export interface Story {
  id: string;
  title: string | null;
  prompt: string;
  genre: string;
  storyText: string | null;
  status: GenerationStatus;
  modelUsed: string | null;
  tokenCount: number | null;
  errorMessage: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface Video {
  id: string;
  prompt: string;
  durationSecs: number;
  status: GenerationStatus;
  videoUrl: string | null;
  errorMessage: string | null;
  storyId: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface StoryGenerateRequest {
  prompt: string;
  genre: string;
}

export interface VideoGenerateRequest {
  prompt: string;
  durationSeconds: number;
  storyId?: string;
}

/** Spring Data Page wrapper */
export interface Page<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
  size: number;
  number: number;      // Current page (0-indexed)
  first: boolean;
  last: boolean;
}
