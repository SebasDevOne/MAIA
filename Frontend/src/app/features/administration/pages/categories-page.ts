import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  ElementRef,
  inject,
  Injector,
  OnInit,
  signal,
} from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule } from '@angular/forms';
import { CatalogService } from '@shared/data-access/catalog.service';
import { FieldError, isInvalid } from '@shared/forms/field-error';
import { focusFirstInvalid } from '@shared/forms/server-errors';
import { numberRule, textRule } from '@shared/forms/validators';
import { ConfirmDialog } from '@shared/ui/confirm-dialog';
import { Icon } from '@shared/ui/icon';
import { PageHeader } from '@shared/ui/page-header';
import { Alert, Empty, ErrorState, Loading } from '@shared/ui/view-state';
import { AdminList } from '../data-access/admin-list';
import { AdministrationApi } from '../data-access/administration.api';
import {
  CATEGORY_NAME,
  CATEGORY_NAME_MESSAGE,
  focusOpenForm,
  showFormError,
  toNumber,
  trimOrNull,
} from '../forms/admin-validators';
import { Category, CategoryRequest, SUPPORT_LEVELS } from '../models/admin.models';

/**
 * Categorías: es el patrón de las demás pantallas (lista, crear, editar y desactivar).
 * Tras cualquier cambio se limpia la caché de `CatalogService` para que el resto de la app la vea.
 */
@Component({
  selector: 'app-categories-page',
  imports: [
    ReactiveFormsModule,
    FieldError,
    ConfirmDialog,
    Icon,
    PageHeader,
    Alert,
    Empty,
    ErrorState,
    Loading,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-page-header
      title="Categorías"
      subtitle="Clasifican los tickets y definen el nivel de soporte mínimo para atenderlos."
    >
      @if (editing() === null) {
        <button type="button" class="btn btn-primary" (click)="openNew()">
          <app-icon name="plus" [size]="14" /> Nueva categoría
        </button>
      }
    </app-page-header>

    @if (list.notice(); as notice) {
      <app-alert [tone]="notice.tone" class="mb-3 block">{{ notice.text }}</app-alert>
    }

    @if (editing() !== null) {
      <form
        data-autofocus
        class="panel mb-4 space-y-4 p-4"
        [formGroup]="form"
        (ngSubmit)="submit()"
        novalidate
        aria-labelledby="category-form-title"
      >
        <h2 id="category-form-title">
          {{ editing() === 'new' ? 'Nueva categoría' : 'Editar categoría' }}
        </h2>
        @if (formError(); as message) {
          <app-alert tone="danger">{{ message }}</app-alert>
        }
        <div class="grid gap-4 sm:grid-cols-[2fr_1fr]">
          <div>
            <label class="field-label" for="category-name">Nombre</label>
            <input
              id="category-name"
              class="input"
              formControlName="name"
              maxlength="80"
              autocomplete="off"
              [attr.aria-invalid]="invalid(form.controls.name)"
              aria-describedby="category-name-error"
            />
            <app-field-error id="category-name-error" [control]="form.controls.name" />
          </div>
          <div>
            <label class="field-label" for="category-level">Nivel de soporte mínimo</label>
            <select
              id="category-level"
              class="input"
              formControlName="minSupportLevel"
              [attr.aria-invalid]="invalid(form.controls.minSupportLevel)"
              aria-describedby="category-level-error"
            >
              @for (level of levels; track level) {
                <option [ngValue]="level">Nivel {{ level }}</option>
              }
            </select>
            <app-field-error id="category-level-error" [control]="form.controls.minSupportLevel" />
          </div>
        </div>
        <div>
          <label class="field-label" for="category-description">Descripción (opcional)</label>
          <textarea
            id="category-description"
            class="input min-h-20"
            formControlName="description"
            maxlength="250"
            [attr.aria-invalid]="invalid(form.controls.description)"
            aria-describedby="category-description-error"
          ></textarea>
          <app-field-error
            id="category-description-error"
            [control]="form.controls.description"
          />
        </div>
        <div class="flex justify-end gap-2">
          <button type="button" class="btn btn-secondary" (click)="close()">Cancelar</button>
          <button type="submit" class="btn btn-primary" [disabled]="list.busy()">
            {{ list.busy() ? 'Guardando…' : 'Guardar' }}
          </button>
        </div>
      </form>
    }

    @if (list.error(); as error) {
      <app-error-state [message]="error.message" (retry)="list.load()" />
    } @else if (list.loading() && !list.loaded()) {
      <app-loading variant="table" label="Cargando categorías…" />
    } @else if (list.items().length === 0) {
      <app-empty
        title="No hay categorías activas"
        hint="Crea la primera: los clientes no pueden clasificar tickets sin categorías."
      />
    } @else {
      <div class="panel overflow-x-auto" [attr.aria-busy]="list.loading()">
        <table class="data-table">
          <caption class="sr-only">
            Categorías activas
          </caption>
          <thead>
            <tr>
              <th scope="col">Nombre</th>
              <th scope="col">Descripción</th>
              <th scope="col">Nivel mínimo</th>
              <th scope="col"><span class="sr-only">Acciones</span></th>
            </tr>
          </thead>
          <tbody>
            @for (category of list.items(); track category.id) {
              <tr>
                <td class="font-medium">{{ category.name }}</td>
                <td class="text-muted">{{ category.description || '—' }}</td>
                <td>Nivel {{ category.minSupportLevel }}</td>
                <td class="text-right whitespace-nowrap">
                  <button
                    type="button"
                    class="btn btn-ghost"
                    [attr.aria-label]="'Editar ' + category.name"
                    (click)="openEdit(category)"
                  >
                    Editar
                  </button>
                  <button
                    type="button"
                    class="btn btn-ghost text-danger"
                    [attr.aria-label]="'Desactivar ' + category.name"
                    (click)="toDeactivate.set(category)"
                  >
                    Desactivar
                  </button>
                </td>
              </tr>
            }
          </tbody>
        </table>
      </div>
    }

    <app-confirm-dialog
      [open]="toDeactivate() !== null"
      title="Desactivar categoría"
      confirmLabel="Desactivar"
      [danger]="true"
      [busy]="list.busy()"
      (confirmed)="deactivate()"
      (closed)="toDeactivate.set(null)"
    >
      ¿Desactivar <strong>{{ toDeactivate()?.name }}</strong>? Dejará de aparecer al crear
      tickets. No se puede si tiene tickets abiertos. La puedes reactivar en Inactivos.
    </app-confirm-dialog>
  `,
})
export class CategoriesPage implements OnInit {
  private readonly api = inject(AdministrationApi);
  private readonly catalog = inject(CatalogService);
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef);
  private readonly injector = inject(Injector);

  protected readonly list = new AdminList(() => this.api.categories(), inject(DestroyRef));
  protected readonly levels = SUPPORT_LEVELS;
  protected readonly invalid = isInvalid;

  /** null: formulario cerrado; 'new': creando; una categoría: editándola. */
  protected readonly editing = signal<Category | 'new' | null>(null);
  protected readonly formError = signal<string | null>(null);
  protected readonly toDeactivate = signal<Category | null>(null);

  protected readonly form = new FormGroup({
    name: new FormControl('', {
      nonNullable: true,
      validators: textRule('El nombre', {
        required: true,
        max: 80,
        pattern: CATEGORY_NAME,
        patternMessage: CATEGORY_NAME_MESSAGE,
      }),
    }),
    description: new FormControl('', {
      nonNullable: true,
      validators: textRule('La descripción', { max: 250, trim: false }),
    }),
    minSupportLevel: new FormControl<number>(1, {
      nonNullable: true,
      validators: numberRule('El nivel de soporte', {
        required: true,
        integer: true,
        min: 1,
        max: 3,
      }),
    }),
  });

  ngOnInit(): void {
    this.list.load();
  }

  protected openNew(): void {
    this.form.reset({ name: '', description: '', minSupportLevel: 1 });
    this.open('new');
  }

  protected openEdit(category: Category): void {
    this.form.reset({
      name: category.name,
      description: category.description ?? '',
      minSupportLevel: category.minSupportLevel,
    });
    this.open(category);
  }

  protected close(): void {
    this.editing.set(null);
    this.formError.set(null);
  }

  protected submit(): void {
    const editing = this.editing();
    if (editing === null || this.list.busy()) return;
    if (this.form.invalid) {
      focusFirstInvalid(this.form, this.host.nativeElement);
      return;
    }
    const value = this.form.getRawValue();
    const body: CategoryRequest = {
      name: value.name.trim(),
      description: trimOrNull(value.description),
      minSupportLevel: toNumber(value.minSupportLevel),
    };
    this.formError.set(null);
    this.list.run(
      editing === 'new'
        ? this.api.createCategory(body)
        : this.api.updateCategory(editing.id, body),
      {
        success:
          editing === 'new' ? `Se creó la categoría ${body.name}.` : `Se guardó ${body.name}.`,
        done: () => {
          this.catalog.clear();
          this.close();
        },
        failed: (error) => showFormError(this.form, error, this.formError),
      },
    );
  }

  protected deactivate(): void {
    const category = this.toDeactivate();
    if (!category) return;
    this.list.run(this.api.deactivateCategory(category.id), {
      success: `Se desactivó ${category.name}.`,
      done: () => this.catalog.clear(),
    });
    this.toDeactivate.set(null);
  }

  private open(target: Category | 'new'): void {
    this.list.clearNotice();
    this.formError.set(null);
    this.editing.set(target);
    focusOpenForm(this.host.nativeElement, this.injector);
  }
}
