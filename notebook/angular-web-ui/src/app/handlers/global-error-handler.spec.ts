import {MatSnackBar} from '@angular/material/snack-bar';
import {TestBed} from '@angular/core/testing';
import {CONFIG} from '../config';
import {GlobalErrorHandler} from './global-error-handler';

describe('GlobalErrorHandler', () => {

  const open = vi.fn();
  let handler: GlobalErrorHandler;

  beforeEach(() => {
    open.mockClear();
    vi.spyOn(console, 'error').mockImplementation(() => undefined);
    TestBed.configureTestingModule({
      providers: [
        GlobalErrorHandler,
        {provide: MatSnackBar, useValue: {open}},
        {provide: CONFIG, useValue: {coordinatorUrl: 'http://host:1'}}
      ]
    });
    handler = TestBed.inject(GlobalErrorHandler);
  });

  it('shows the message of a plain error', () => {
    handler.handleError(new Error('broken'));

    expect(open).toHaveBeenCalledWith('broken', 'Close');
  });

  it('shows the message of a rejected promise', () => {
    handler.handleError({rejection: new Error('rejected')});

    expect(open).toHaveBeenCalledWith('rejected', 'Close');
  });

});
