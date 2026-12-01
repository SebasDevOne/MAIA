import { ChangeDetectionStrategy, Component } from '@angular/core';
import { UnderConstruction } from '@shared/ui/under-construction';

@Component({
  selector: 'app-placeholder-page',
  imports: [UnderConstruction],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `<app-under-construction
    title="Administración"
    hint="Aquí estarán categorías, clientes, técnicos, reglas SLA, artículos y usuarios."
  />`,
})
export class PlaceholderPage {}
