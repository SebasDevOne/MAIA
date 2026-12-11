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
import { textRule } from '@shared/forms/validators';
import { ConfirmDialog } from '@shared/ui/confirm-dialog';
import { Icon } from '@shared/ui/icon';
import { PageHeader } from '@shared/ui/page-header';
import { Alert, Empty, ErrorState, Loading } from '@shared/ui/view-state';
import { AdminList } from '../data-access/admin-list';
import { AdministrationApi } from '../data-access/administration.api';
import {
  focusOpenForm,
  showFormError,
  TAX_ID,
  TAX_ID_MESSAGE,
  trimOrNull,
} from '../forms/admin-validators';
import { Customer, CustomerRequest } from '../models/admin.models';

/** Clientes (HU-23). El tipo es opcional: sin tipo, el agente aplica el factor 1,00. */
@Component({
  selector: 'app-customers-page',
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
      title="Clientes"
      subtitle="Empresas o personas que reportan tickets, con su tipo de cliente."
    >
      @if (editing() === null) {
        <button type="button" class="btn btn-primary" (click)="openNew()">
          <app-icon name="plus" [size]="14" /> Nuevo cliente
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
        aria-labelledby="customer-form-title"
      >
        <h2 id="customer-form-title">
          {{ editing() === 'new' ? 'Nuevo cliente' : 'Editar cliente' }}
        </h2>
        @if (formError(); as message) {
          <app-alert tone="danger">{{ message }}</app-alert>
        }
        <div class="grid gap-4 sm:grid-cols-3">
          <div class="sm:col-span-3">
            <label class="field-label" for="customer-name">Nombre</label>
            <input
              id="customer-name"
              class="input"
              formControlName="name"
              maxlength="150"
              autocomplete="off"
              [attr.aria-invalid]="invalid(form.controls.name)"
              aria-describedby="customer-name-error"
            />
            <app-field-error id="customer-name-error" [control]="form.controls.name" />
          </div>
          <div>
            <label class="field-label" for="customer-tax">NIT o identificación (opcional)</label>
            <input
              id="customer-tax"
              class="input"
              formControlName="taxId"
              maxlength="20"
              autocomplete="off"
              [attr.aria-invalid]="invalid(form.controls.taxId)"
              aria-describedby="customer-tax-error"
            />
            <app-field-error id="customer-tax-error" [control]="form.controls.taxId" />
          </div>
          <div class="sm:col-span-2">
            <label class="field-label" for="customer-type">Tipo de cliente</label>
            <select
              id="customer-type"
              class="input"
              formControlName="customerTypeId"
              [attr.aria-invalid]="invalid(form.controls.customerTypeId)"
              aria-describedby="customer-type-error"
            >
              <option [ngValue]="null">Sin tipo (factor 1,00)</option>
              @for (type of types.items(); track type.id) {
                <option [ngValue]="type.id">
                  {{ type.name }} · factor {{ type.priorityFactor | number: '1.2-2' }}
                </option>
              }
            </select>
            @if (types.error(); as error) {
              <p class="text-danger mt-1 text-xs">
                No se pudieron cargar los tipos: {{ error.message }}
              </p>
            }
            <app-field-error id="customer-type-error" [control]="form.controls.customerTypeId" />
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
      <app-loading variant="table" label="Cargando clientes…" />
    } @else if (list.items().length === 0) {
      <app-empty title="No hay clientes activos" />
    } @else {
      <div class="panel overflow-x-auto" [attr.aria-busy]="list.loading()">
        <table class="data-table">
          <caption class="sr-only">
            Clientes activos
          </caption>
          <thead>
            <tr>
              <th scope="col">Nombre</th>
              <th scope="col">Identificación</th>
              <th scope="col">Tipo</th>
              <th scope="col">Factor</th>
              <th scope="col"><span class="sr-only">Acciones</span></th>
            </tr>
          </thead>
          <tbody>
            @for (customer of list.items(); track customer.id) {
              <tr>
                <td class="font-medium">{{ customer.name }}</td>
                <td>{{ customer.taxId || '—' }}</td>
                <td>{{ customer.customerTypeName || 'Sin tipo' }}</td>
                <td>{{ (customer.priorityFactor ?? 1) | number: '1.2-2' }}</td>
                <td class="text-right whitespace-nowrap">
                  <button
                    type="button"
                    class="btn btn-ghost"
                    [attr.aria-label]="'Editar ' + customer.name"
                    (click)="openEdit(customer)"
                  >
                    Editar
                  </button>
                  <button
                    type="button"
                    class="btn btn-ghost text-danger"
                    [attr.aria-label]="'Desactivar ' + customer.name"
                    (click)="toDeactivate.set(customer)"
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
      title="Desactivar cliente"
      confirmLabel="Desactivar"
      [danger]="true"
      [busy]="list.busy()"
      (confirmed)="deactivate()"
      (closed)="toDeactivate.set(null)"
    >
      ¿Desactivar <strong>{{ toDeactivate()?.name }}</strong>? No se puede si tiene tickets
      abiertos. Lo puedes reactivar en Inactivos.
    </app-confirm-dialog>
  `,
})
export class CustomersPage implements OnInit {
  private readonly api = inject(AdministrationApi);
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef);
  private readonly injector = inject(Injector);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly list = new AdminList(() => this.api.customers(), this.destroyRef);
  /** Tipos activos para el selector. */
  protected readonly types = new AdminList(() => this.api.customerTypes(), this.destroyRef);
  protected readonly invalid = isInvalid;
  protected readonly editing = signal<Customer | 'new' | null>(null);
  protected readonly formError = signal<string | null>(null);
  protected readonly toDeactivate = signal<Customer | null>(null);

  protected readonly form = new FormGroup({
    name: new FormControl('', {
      nonNullable: true,
      validators: textRule('El nombre', { required: true, max: 150 }),
    }),
    taxId: new FormControl('', {
      nonNullable: true,
      validators: textRule('La identificación', {
        max: 20,
        pattern: TAX_ID,
        patternMessage: TAX_ID_MESSAGE,
      }),
    }),
    customerTypeId: new FormControl<number | null>(null),
  });

  ngOnInit(): void {
    this.list.load();
  }

  protected openNew(): void {
    this.form.reset({ name: '', taxId: '', customerTypeId: null });
    this.open('new');
  }

  protected openEdit(customer: Customer): void {
    this.form.reset({
      name: customer.name,
      taxId: customer.taxId ?? '',
      customerTypeId: customer.customerTypeId,
    });
    this.open(customer);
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
    const body: CustomerRequest = {
      name: value.name.trim(),
      taxId: trimOrNull(value.taxId),
      customerTypeId: value.customerTypeId,
    };
    this.formError.set(null);
    this.list.run(
      editing === 'new'
        ? this.api.createCustomer(body)
        : this.api.updateCustomer(editing.id, body),
      {
        success: editing === 'new' ? `Se creó el cliente ${body.name}.` : `Se guardó ${body.name}.`,
        done: () => this.close(),
        failed: (error) => showFormError(this.form, error, this.formError),
      },
    );
  }

  protected deactivate(): void {
    const customer = this.toDeactivate();
    if (!customer) return;
    this.list.run(this.api.deactivateCustomer(customer.id), {
      success: `Se desactivó ${customer.name}.`,
    });
    this.toDeactivate.set(null);
  }

  private open(target: Customer | 'new'): void {
    this.list.clearNotice();
    this.formError.set(null);
    this.editing.set(target);
    // Los tipos se recargan al abrir: pudieron crearse o desactivarse en otra pestaña.
    this.types.load();
    focusOpenForm(this.host.nativeElement, this.injector);
  }
}
