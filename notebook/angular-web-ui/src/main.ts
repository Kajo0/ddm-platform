import {bootstrapApplication} from '@angular/platform-browser';
import {App} from './app/app';
import {appConfig} from './app/app.config';
import {loadConfig} from './app/config';

loadConfig()
  .then(config => bootstrapApplication(App, appConfig(config)))
  .catch(error => {
    console.error(error);
    document.body.textContent = error.message;
  });
