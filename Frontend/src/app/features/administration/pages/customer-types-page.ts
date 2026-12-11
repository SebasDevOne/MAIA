import { DecimalPipe } from '@angular/common';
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
  CUSTOMER_TYPE_NAME,
  CUSTOMER_TYPE_NAME_MESSAGE,
  focusOpenForm,
  showFormError,
  toNumber,
} from '../forms/admin-validators';
import { CustomerType, CustomerTypeRequest } from '../models/admin.models';

/** Tipos de cliente (HU-23) y su factor de prioridad, que usa el agente al priorizar. */
@Component({
  selector: 'app-customer-types-page',
  imports: [
    DecimalPipe,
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
      title="Tipos de cliente"
      subtitle="El factor de prioridad (0,01 a 1,50) multiplica la prioridad que calcula el agente."
    >
      @if (editing() === null) {
        <button type="button" class="btn btn-primary" (click)="openNew()">
          <app-icon name="plus" [size]="14" /> Nuevo tipo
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
        aria-labelledby="type-form-title"
      >
        <h2 id="type-form-title">
          {{ editing() === 'new' ? 'Nuevo tipo de cliente' : 'Editar tipo de cliente' }}
        </h2>
        @if (formError(); as message) {
          <app-alert tone="danger">{{ message }}</app-alert>
        }
        <div class="grid gap-4 sm:grid-cols-2">
          <div>
            <label class="field-label" for="type-name">Nombre</label>
            <input
              id="type-name"
              class="input uppercase"
              formControlName="name"
              maxlength="30"
              autocomplete="off"
              placeholder="Ej.: VIP"
              [attr.aria-invalid]="invalid(form.controls.name)"
              aria-describedby="type-name-hint type-name-error"
            />
            <p id="type-name-hint" class="text-muted mt-1 text-xs">
              Se guarda en mayúsculas. Sin tildes ni espacios.
            </p>
            <app-field-error id="type-name-error" [control]="form.controls.name" />
          </div>
          <div>
            <label class="field-label" for="type-factor">Factor de prioridad</label>
            <input
              id="type-factor"
              class="input"
              formControlName="priorityFactor"
              inputmode="decimal"
              autocomplete="off"
              placeholder="1.00"
              [attr.aria-invalid]="invalid(form.controls.priorityFactor)"
              aria-describedby="type-factor-error"
            />
            <app-field-error id="type-factor-error" [control]="form.controls.priorityFactor" />
          </div>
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
      <app-loading variant="table" label="Cargando tipos de cliente…" />
    } @else if (list.items().length === 0) {
      <app-empty
        title="No hay tipos de cliente activos"
        hint="Sin tipo, el agente aplica el factor neutro 1,00."
      />
    } @else {
      <div class="panel overflow-x-auto" [attr.aria-busy]="list.loading()">
        <table class="data-table">
          <caption class="sr-only">
            Tipos de cliente activos
          </caption>
          <thead>
            <tr>
              <th scope="col">Nombre</th>
              <th scope="col">Factor de prioridad</th>
              <th scope="col"><span class="sr-only">Acciones</span></th>
            </tr>
          </thead>
          <tbody>
            @for (type of list.items(); track type.id) {
              <tr>
                <td class="font-medium">{{ type.name }}</td>
                <td>{{ type.priorityFactor | number: '1.2-2' }}</td>
                <td class="text-right whitespace-nowrap">
                  <button
                    type="button"
                    class="btn btn-ghost"
                    [attr.aria-label]="'Editar ' + type.name"
                    (click)="openEdit(type)"
                  >
                    Editar
                  </button>
                  <button
                    type="button"
                    class="btn btn-ghost text-danger"
                    [attr.aria-label]="'Desactivar ' + type.name"
                    (click)="toDeactivate.set(type)"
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
      title="Desactivar tipo de cliente"
      confirmLabel="Desactivar"
      [danger]="true"
      [busy]="list.busy()"
      (confirmed)="deactivate()"
      (closed)="toDeactivate.set(null)"
    >
      ¿Desactivar <strong>{{ toDeactivate()?.name }}</strong>? No se puede si tiene clientes
      activos. Lo puedes reactivar en Inactivos.
    </app-confirm-dialog>
  `,
})
export class CustomerTypesPage implements OnInit {
  private readonly api = inject(AdministrationApi);
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef);
  private readonly injector = inject(Injector);

  protected readonly list = new AdminList(() => this.api.customerTypes(), inject(DestroyRef));
  protected readonly invalid = isInvalid;
  protected readonly editing = signal<CustomerType | 'new' | null>(null);
  protected readonly formError = signal<string | null>(null);
  protected readonly toDeactivate = signal<CustomerType | null>(null);

  protected readonly form = new FormGroup({
    name: new FormControl('', {
      nonNullable: true,
      validators: textRule('El nombre', {
        required: true,
        max: 30,
        pattern: CUSTOMER_TYPE_NAME,
        patternMessage: CUSTOMER_TYPE_NAME_MESSAGE,
      }),
    }),
    priorityFactor: new FormControl('1.00', {
      nonNullable: true,
      validators: numberRule('El factor de prioridad', {
        required: true,
        min: 0.01,
        max: 1.5,
        maxDecimals: 2,
      }),
    }),
  });

  ngOnInit(): void {
    this.list.load();
  }

  protected openNew(): void {
    this.form.reset({ name: '', priorityFactor: '1.00' });
    this.open('new');
  }

  protected openEdit(type: CustomerType): void {
    this.form.reset({ name: type.name, priorityFactor: toNumber(type.priorityFactor).toFixed(2) });
    this.open(type);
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
    const body: CustomerTypeRequest = {
      name: value.name.trim().toUpperCase(),
      priorityFactor: toNumber(value.priorityFactor),
    };
    this.formError.set(null);
    this.list.run(
      editing === 'new'
        ? this.api.createCustomerType(body)
        : this.api.updateCustomerType(editing.id, body),
      {
        success: editing === 'new' ? `Se creó el tipo ${body.name}.` : `Se guardó ${body.name}.`,
        done: () => this.close(),
        failed: (error) => showFormError(this.form, error, this.formError),
      },
    );
  }

  protected deactivate(): void {
    const type = this.toDeactivate();
    if (!type) return;
    this.list.run(this.api.deactivateCustomerType(type.id), {
      success: `Se desactivó el tipo ${type.name}.`,
    });
    this.toDeactivate.set(null);
  }

  private open(target: CustomerType | 'new'): void {
    this.list.clearNotice();
    this.formError.set(null);
    this.editing.set(target);
    focusOpenForm(this.host.nativeElement, this.injector);
  }
}
