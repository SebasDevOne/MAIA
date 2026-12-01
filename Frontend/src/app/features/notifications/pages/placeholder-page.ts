import { ChangeDetectionStrategy, Component } from '@angular/core';
import { UnderConstruction } from '@shared/ui/under-construction';

@Component({
  selector: 'app-placeholder-page',
  imports: [UnderConstruction],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `<app-under-construction
    title="Notificaciones"
    hint="Aquí verás las asignaciones, escalamientos y alertas de SLA."
  />`,
})
export class PlaceholderPage {}
