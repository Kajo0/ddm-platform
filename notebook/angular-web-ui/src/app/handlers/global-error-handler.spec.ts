import {NgZone} from '@angular/core';
import {MatSnackBar} from '@angular/material/snack-bar';
import {GlobalErrorHandler} from './global-error-handler';

describe('GlobalErrorHandler', () => {

  const snackBar = jasmine.createSpyObj<MatSnackBar>('MatSnackBar', ['open']);
  const zone = {run: (fn: () => unknown) => fn()} as NgZone;
  const handler = new GlobalErrorHandler(snackBar, zone);

  it('shows the message of a plain error', () => {
    handler.handleError(new Error('broken'));

    expect(snackBar.open).toHaveBeenCalledWith('broken', 'OK');
  });

  it('shows the message of a rejected promise', () => {
    handler.handleError({rejection: new Error('rejected')});

    expect(snackBar.open).toHaveBeenCalledWith('rejected', 'OK');
  });

});
