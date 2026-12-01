import { ChangeDetectionStrategy, Component, input } from '@angular/core';

/** Marco común de login y registro. */
@Component({
  selector: 'app-auth-card',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <main class="flex min-h-dvh items-center justify-center px-4 py-10">
      <div class="w-full max-w-sm">
        <div class="mb-6">
          <p class="text-primary text-sm font-semibold tracking-wide">MAIA</p>
          <p class="text-muted text-xs">Mesa de ayuda inteligente</p>
        </div>
        <section class="panel p-5">
          <h1 class="mb-4">{{ title() }}</h1>
          <ng-content />
        </section>
        <div class="text-muted mt-4 text-center text-sm">
          <ng-content select="[footer]" />
        </div>
      </div>
    </main>
  `,
})
export class AuthCard {
  readonly title = input.required<string>();
}
