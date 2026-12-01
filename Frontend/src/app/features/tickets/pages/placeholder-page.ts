import { ChangeDetectionStrategy, Component } from '@angular/core';
import { UnderConstruction } from '@shared/ui/under-construction';

@Component({
  selector: 'app-placeholder-page',
  imports: [UnderConstruction],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `<app-under-construction title="Tickets" />`,
})
export class PlaceholderPage {}
