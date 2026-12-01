import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { EnumMeta, priorityMeta, roleMeta, statusMeta, Tone } from '@shared/domain/labels';
import { Icon } from './icon';

const TONE_CLASSES: Record<Tone, string> = {
  neutral: 'bg-neutral-soft text-text',
  info: 'bg-info-soft text-info',
  success: 'bg-success-soft text-success',
  warning: 'bg-warning-soft text-warning',
  danger: 'bg-danger-soft text-danger',
};

/** Etiqueta con icono + texto + tono. Recibe el valor del enum y su tipo. */
@Component({
  selector: 'app-badge',
  imports: [Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <span
      class="inline-flex items-center gap-1 rounded-md px-2 py-0.5 text-xs font-medium whitespace-nowrap ring-1 ring-current/15 ring-inset"
      [class]="toneClass()"
    >
      <app-icon [name]="meta().icon" [size]="12" />
      {{ meta().label }}
    </span>
  `,
})
export class Badge {
  readonly kind = input<'status' | 'priority' | 'role' | 'custom'>('custom');
  readonly value = input<string | null | undefined>(null);
  /** Solo para kind="custom". */
  readonly custom = input<EnumMeta | null>(null);

  protected readonly meta = computed<EnumMeta>(() => {
    const v = this.value();
    switch (this.kind()) {
      case 'status':
        return statusMeta(v);
      case 'priority':
        return priorityMeta(v);
      case 'role':
        return roleMeta(v);
      default:
        return this.custom() ?? { label: v ?? '', tone: 'neutral', icon: 'help' };
    }
  });

  protected readonly toneClass = computed(() => TONE_CLASSES[this.meta().tone]);
}
