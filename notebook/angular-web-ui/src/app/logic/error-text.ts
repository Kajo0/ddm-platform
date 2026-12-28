import {HttpErrorResponse} from '@angular/common/http';

export function errorText(error: unknown, coordinatorUrl: string): string {
  if (!(error instanceof HttpErrorResponse)) {
    return (error as Error)?.message || String(error);
  }
  if (error.status === 0) {
    return `No response from the coordinator at ${coordinatorUrl}. `
      + 'Start it with "./gradlew :coordinator:bootRun" in the platform directory and try again.';
  }
  return messageOf(error.error) || error.message;
}

function messageOf(body: unknown): string | undefined {
  if (typeof body !== 'string') {
    return (body as { message?: string } | null)?.message;
  }
  try {
    return JSON.parse(body).message ?? body;
  } catch {
    return body;
  }
}
