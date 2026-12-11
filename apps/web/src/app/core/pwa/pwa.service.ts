import { DestroyRef, Injectable, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { fromEvent } from 'rxjs';
interface InstallPrompt extends Event {
  prompt(): Promise<void>;
  userChoice: Promise<{ outcome: string }>;
}

@Injectable({ providedIn: 'root' })
export class PwaService {
  readonly online = signal(navigator.onLine);
  readonly installable = signal(false);
  private prompt: InstallPrompt | null = null;
  constructor() {
    const destroy = inject(DestroyRef);
    fromEvent(window, 'online')
      .pipe(takeUntilDestroyed(destroy))
      .subscribe(() => this.online.set(true));
    fromEvent(window, 'offline')
      .pipe(takeUntilDestroyed(destroy))
      .subscribe(() => this.online.set(false));
    fromEvent<InstallPrompt>(window, 'beforeinstallprompt')
      .pipe(takeUntilDestroyed(destroy))
      .subscribe((e) => {
        e.preventDefault();
        this.prompt = e;
        this.installable.set(true);
      });
    fromEvent(window, 'appinstalled')
      .pipe(takeUntilDestroyed(destroy))
      .subscribe(() => {
        this.prompt = null;
        this.installable.set(false);
      });
  }
  async install() {
    const prompt = this.prompt;
    if (!prompt) return;
    await prompt.prompt();
    await prompt.userChoice;
    this.prompt = null;
    this.installable.set(false);
  }
}
