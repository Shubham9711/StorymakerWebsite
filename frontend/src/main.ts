import { bootstrapApplication } from '@angular/platform-browser';
import { AppComponent } from './app/app.component';
import { appConfig } from './app/app.config';

/**
 * Angular 17 standalone bootstrap.
 * No NgModule — appConfig wires all providers (router, HttpClient, interceptors).
 */
bootstrapApplication(AppComponent, appConfig).catch((err) =>
  console.error(err)
);
