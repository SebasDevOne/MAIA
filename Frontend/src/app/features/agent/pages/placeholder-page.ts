import { ChangeDetectionStrategy, Component } from '@angular/core';
import { UnderConstruction } from '@shared/ui/under-construction';

@Component({
  selector: 'app-placeholder-page',
  imports: [UnderConstruction],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `<app-under-construction
    title="Agente"
    hint="Aquí estarán la bandeja de revisión, el expediente del agente y sus ajustes."
  />`,
})
export class PlaceholderPage {}
