import {ErrorHandler, inject, Injectable} from '@angular/core';
import {MatSnackBar} from '@angular/material/snack-bar';
import {CONFIG} from '../config';
import {errorText} from '../logic/error-text';

@Injectable()
export class GlobalErrorHandler implements ErrorHandler {

  private readonly snackBar = inject(MatSnackBar);
  private readonly config = inject(CONFIG);

  handleError(error: any) {
    console.error(error);
    this.snackBar.open(errorText(error?.rejection ?? error, this.config.coordinatorUrl), 'Close');
  }

}
