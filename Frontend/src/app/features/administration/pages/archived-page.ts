import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  inject,
  OnInit,
  signal,
} from '@angular/core';
import { CatalogService } from '@shared/data-access/catalog.service';
import { PageHeader } from '@shared/ui/page-header';
import { Alert, Empty, ErrorState, Loading } from '@shared/ui/view-state';
import { AdminList } from '../data-access/admin-list';
import { AdministrationApi } from '../data-access/administration.api';
import {
  ARCHIVED_LABELS,
  ARCHIVED_RESOURCES,
  ArchivedRecord,
  ArchivedResource,
} from '../models/admin.models';

/**
 * Registros desactivados (borrado lógico) y su reactivación. Un 409 explica por qué no se puede
 * (por ejemplo, un cliente cuyo tipo sigue inactivo o un artículo de una categoría inactiva).
 */
@Component({
  selector: 'app-archived-page',
  imports: [PageHeader, Alert, Empty, ErrorState, Loading],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-page-header
      title="Inactivos"
      subtitle="Lo que se desactivó no se borra: aquí lo puedes reactivar."
    />

    <div class="mb-4 flex flex-wrap gap-2" role="group" aria-label="Tipo de registro">
      @for (item of resources; track item) {
        <button
          type="button"
          class="btn"
          [class.btn-primary]="resource() === item"
          [class.btn-secondary]="resource() !== item"
          [attr.aria-pressed]="resource() === item"
          (click)="select(item)"
        >
          {{ labels[item] }}
        </button>
      }
    </div>

    @if (list.notice(); as notice) {
      <app-alert [tone]="notice.tone" class="mb-3 block">{{ notice.text }}</app-alert>
    }

    @if (list.error(); as error) {
      <app-error-state [message]="error.message" (retry)="list.load()" />
    } @else if (list.loading() && !list.loaded()) {
      <app-loading variant="table" label="Cargando inactivos…" />
    } @else if (list.items().length === 0) {
      <app-empty
        [title]="'Sin registros inactivos en ' + labels[resource()]"
        icon="check"
      />
    } @else {
      <div class="panel overflow-x-auto" [attr.aria-busy]="list.loading()">
        <table class="data-table">
          <caption class="sr-only">
            Inactivos: {{ labels[resource()] }}
          </caption>
          <thead>
            <tr>
              <th scope="col">ID</th>
              <th scope="col">Nombre</th>
              <th scope="col"><span class="sr-only">Acciones</span></th>
            </tr>
          </thead>
          <tbody>
            @for (record of list.items(); track record.id) {
              <tr>
                <td class="text-muted">{{ record.id }}</td>
                <td class="font-medium">{{ record.name }}</td>
                <td class="text-right">
                  <button
                    type="button"
                    class="btn btn-secondary"
                    [attr.aria-label]="'Reactivar ' + record.name"
                    [disabled]="list.busy()"
                    (click)="activate(record)"
                  >
                    Reactivar
                  </button>
                </td>
              </tr>
            }
          </tbody>
        </table>
      </div>
    }
  `,
})
export class ArchivedPage implements OnInit {
  private readonly api = inject(AdministrationApi);
  private readonly catalog = inject(CatalogService);

  protected readonly resources = ARCHIVED_RESOURCES;
  protected readonly labels = ARCHIVED_LABELS;
  protected readonly resource = signal<ArchivedResource>('categories');
  protected readonly list = new AdminList(
    () => this.api.archived(this.resource()),
    inject(DestroyRef),
  );

  ngOnInit(): void {
    this.list.load();
  }

  protected select(resource: ArchivedResource): void {
    if (resource === this.resource()) return;
    this.resource.set(resource);
    this.list.clearNotice();
    this.list.items.set([]);
    this.list.loaded.set(false);
    this.list.load();
  }

  protected activate(record: ArchivedRecord): void {
    const resource = this.resource();
    this.list.run(this.api.activate(resource, record.id), {
      success: `Se reactivó ${record.name}.`,
      done: () => {
        if (resource === 'categories') this.catalog.clear();
      },
    });
  }
}
