import {InjectionToken} from '@angular/core';

export interface Config {
  coordinatorUrl: string;
}

export const CONFIG = new InjectionToken<Config>('config');

export async function loadConfig(): Promise<Config> {
  const response = await fetch('config.json');
  if (!response.ok) {
    throw new Error('config.json is missing. It must contain coordinatorUrl.');
  }
  return response.json();
}
