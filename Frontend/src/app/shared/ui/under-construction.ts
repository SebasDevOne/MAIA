import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { PageHeader } from './page-header';
import { Empty } from './view-state';

/** Página provisional de un módulo que aún no se construye. Se reemplaza por la real. */
@Component({
  selector: 'app-under-construction',
  imports: [PageHeader, Empty],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-page-header [title]="title()" />
    <app-empty icon="wrench" title="Sección en construcción" [hint]="hint()" />
  `,
})
export class UnderConstruction {
  readonly title = input.required<string>();
  readonly hint = input<string | null>(null);
}
