import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { Icon, IconName } from '@shared/ui/icon';
import { Logo } from '@shared/ui/logo';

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
  imports: [Icon, Logo],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './auth-card.html',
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
