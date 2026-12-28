import {Component, inject} from '@angular/core';
import {MatButton} from '@angular/material/button';
import {MAT_DIALOG_DATA, MatDialog, MatDialogActions, MatDialogClose, MatDialogContent, MatDialogTitle} from '@angular/material/dialog';
import {firstValueFrom} from 'rxjs';

interface Question {
  title: string;
  text: string;
  confirm: string;
}

@Component({
  imports: [MatButton, MatDialogTitle, MatDialogContent, MatDialogActions, MatDialogClose],
  template: `
    <h2 mat-dialog-title>{{ question.title }}</h2>
    <mat-dialog-content>{{ question.text }}</mat-dialog-content>
    <mat-dialog-actions align="end">
      <button matButton mat-dialog-close cdkFocusInitial>Cancel</button>
      <button matButton="filled" [mat-dialog-close]="true">{{ question.confirm }}</button>
    </mat-dialog-actions>
  `
})
export class ConfirmationDialog {

  readonly question = inject<Question>(MAT_DIALOG_DATA);

}

export async function confirm(dialog: MatDialog, question: Question): Promise<boolean> {
  return !!await firstValueFrom(dialog.open(ConfirmationDialog, {data: question, maxWidth: '28rem'}).afterClosed());
}
