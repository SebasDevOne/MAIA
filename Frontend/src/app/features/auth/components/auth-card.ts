import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { Icon, IconName } from '@shared/ui/icon';

interface Highlight {
  icon: IconName;
  title: string;
  text: string;
}

/**
 * Marco común de login y registro: panel de marca a la izquierda (solo en pantallas anchas) y el
 * formulario a la derecha. En móvil queda solo el formulario con el logotipo arriba.
 */
@Component({
  selector: 'app-auth-card',
  imports: [Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <main class="grid min-h-dvh lg:grid-cols-[minmax(0,5fr)_minmax(0,6fr)]">
      <aside
        class="bg-brand-deep relative hidden overflow-hidden px-12 py-12 text-white lg:flex lg:flex-col"
        aria-label="Sobre MAIA"
      >
        <!-- Trama de puntos sutil, sin degradados decorativos. -->
        <div
          class="pointer-events-none absolute inset-0 opacity-[0.07]"
          style="background-image: radial-gradient(currentColor 1px, transparent 1px); background-size: 22px 22px"
          aria-hidden="true"
        ></div>
        <div class="relative flex items-center gap-3">
          <span
            class="inline-flex size-10 items-center justify-center rounded-lg bg-white/10 text-lg font-bold ring-1 ring-white/20"
            aria-hidden="true"
            >M</span
          >
          <div>
            <p class="text-lg leading-tight font-semibold">MAIA</p>
            <p class="text-sm text-white/70">Mesa de ayuda inteligente</p>
          </div>
        </div>

        <div class="relative my-auto max-w-md py-10">
          <p class="text-3xl leading-tight font-semibold tracking-tight">
            Cada incidente, en manos de la persona correcta.
          </p>
          <p class="mt-3 text-white/75">
            Reporta un problema y el agente de MAIA lo clasifica, le da prioridad y lo asigna al
            técnico indicado mientras vigila el SLA.
          </p>
          <ul class="mt-8 space-y-5">
            @for (h of highlights; track h.title) {
              <li class="flex gap-3">
                <span
                  class="inline-flex size-9 shrink-0 items-center justify-center rounded-md bg-white/10 ring-1 ring-white/15"
                >
                  <app-icon [name]="h.icon" [size]="18" />
                </span>
                <div>
                  <p class="font-medium">{{ h.title }}</p>
                  <p class="text-sm text-white/70">{{ h.text }}</p>
                </div>
              </li>
            }
          </ul>
        </div>
        <p class="relative text-xs text-white/50">Proyecto universitario · MAIA</p>
      </aside>

      <div class="flex items-center justify-center px-4 py-10 sm:px-8">
        <div class="animate-page-in w-full max-w-sm">
          <div class="mb-8 flex items-center gap-3 lg:hidden">
            <span
              class="bg-primary text-on-primary inline-flex size-9 items-center justify-center rounded-lg font-bold"
              aria-hidden="true"
              >M</span
            >
            <div>
              <p class="leading-tight font-semibold">MAIA</p>
              <p class="text-muted text-xs">Mesa de ayuda inteligente</p>
            </div>
          </div>
          <h1 class="text-2xl">{{ title() }}</h1>
          @if (subtitle()) {
            <p class="text-muted mt-1 text-sm">{{ subtitle() }}</p>
          }
          <div class="mt-6">
            <ng-content />
          </div>
          <div class="text-muted border-line mt-8 border-t pt-5 text-center text-sm">
            <ng-content select="[footer]" />
          </div>
        </div>
      </div>
    </main>
  `,
})
export class AuthCard {
  readonly title = input.required<string>();
  readonly subtitle = input<string | null>(null);

  protected readonly highlights: Highlight[] = [
    {
      icon: 'sparkle',
      title: 'Clasificación automática',
      text: 'La IA entiende el incidente y propone categoría y prioridad.',
    },
    {
      icon: 'clock',
      title: 'SLA bajo control',
      text: 'Alertas y escalamientos antes de que un ticket se venza.',
    },
    {
      icon: 'shield',
      title: 'Revisión humana',
      text: 'Las decisiones dudosas pasan por un administrador.',
    },
  ];
}
