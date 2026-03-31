import { Routes } from '@angular/router';

export const VIDEO_ROUTES: Routes = [
  {
    path: '',
    loadComponent: () =>
      import('./video-list/video-list.component').then((m) => m.VideoListComponent),
    title: 'My Videos — StoryMaker',
  },
  {
    path: 'create',
    loadComponent: () =>
      import('./video-create/video-create.component').then((m) => m.VideoCreateComponent),
    title: 'Create Video — StoryMaker',
  },
  {
    path: ':id',
    loadComponent: () =>
      import('./video-detail/video-detail.component').then((m) => m.VideoDetailComponent),
    title: 'Video — StoryMaker',
  },
];
