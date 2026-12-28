import {provideHttpClient} from '@angular/common/http';
import {ApplicationConfig, ErrorHandler, provideBrowserGlobalErrorListeners} from '@angular/core';
import {MAT_FORM_FIELD_DEFAULT_OPTIONS} from '@angular/material/form-field';
import {CONFIG, Config} from './config';
import {GlobalErrorHandler} from './handlers/global-error-handler';

export function appConfig(config: Config): ApplicationConfig {
  return {
    providers: [
      provideBrowserGlobalErrorListeners(),
      provideHttpClient(),
      {provide: CONFIG, useValue: config},
      {provide: ErrorHandler, useClass: GlobalErrorHandler},
      {provide: MAT_FORM_FIELD_DEFAULT_OPTIONS, useValue: {appearance: 'outline', subscriptSizing: 'dynamic'}}
    ]
  };
}
