import { ChangeDetectionStrategy, Component } from '@angular/core';
import { UnderConstruction } from '@shared/ui/under-construction';

@Component({
  selector: 'app-placeholder-page',
  imports: [UnderConstruction],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `<app-under-construction
    title="Indicadores"
    hint="Aquí estarán los indicadores de la mesa de ayuda y la carga de los técnicos."
  />`,
})
export class PlaceholderPage {}
