import { Routes } from '@angular/router';

export const STORY_ROUTES: Routes = [
  {
    path: '',
    loadComponent: () =>
      import('./story-list/story-list.component').then((m) => m.StoryListComponent),
    title: 'My Stories — StoryMaker',
  },
  {
    path: 'create',
    loadComponent: () =>
      import('./story-create/story-create.component').then((m) => m.StoryCreateComponent),
    title: 'Create Story — StoryMaker',
  },
  {
    path: ':id',
    loadComponent: () =>
      import('./story-detail/story-detail.component').then((m) => m.StoryDetailComponent),
    title: 'Story — StoryMaker',
  },
];
