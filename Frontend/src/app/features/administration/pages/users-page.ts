import {
  ChangeDetectionStrategy,
  Component,
  computed,
  DestroyRef,
  ElementRef,
  inject,
  Injector,
  OnInit,
  signal,
} from '@angular/core';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import { FormControl, FormGroup, ReactiveFormsModule } from '@angular/forms';
import { SessionService } from '@core/auth/session.service';
import { AppError, toAppError } from '@core/http/app-error';
import { PagedList } from '@core/http/paged-list';
import { ROLES, RoleName } from '@shared/domain/enums';
import { roleLabel } from '@shared/domain/labels';
import { FieldError, isInvalid } from '@shared/forms/field-error';
import { focusFirstInvalid } from '@shared/forms/server-errors';
import {
  EMAIL_STRICT,
  numberRule,
  PASSWORD_REQUIREMENTS,
  passwordPolicy,
  textRule,
} from '@shared/forms/validators';
import { Badge } from '@shared/ui/badge';
import { ConfirmDialog } from '@shared/ui/confirm-dialog';
import { Icon } from '@shared/ui/icon';
import { PageHeader } from '@shared/ui/page-header';
import { Paginator } from '@shared/ui/paginator';
import { Alert, Empty, ErrorState, Loading } from '@shared/ui/view-state';
import { DateTimePipe } from '@shared/util/date-time';
import { Observable } from 'rxjs';
import { AdminList, Notice } from '../data-access/admin-list';
import { AdministrationApi } from '../data-access/administration.api';
import {
  focusOpenForm,
  showFormError,
  toNumber,
} from '../forms/admin-validators';
import {
  AdminUser,
  CreatableRole,
  SUPPORT_LEVELS,
  UserFilters,
} from '../models/admin.models';

type Panel =
  | { kind: 'create' }
  | { kind: 'role'; user: AdminUser }
  | { kind: 'customer'; user: AdminUser };

const CREATABLE_ROLES: readonly CreatableRole[] = ['ADMIN', 'SUPERVISOR', 'CUSTOMER'];

/**
 * Usuarios y roles (HU-03). Los técnicos se crean en Técnicos. Nadie puede cambiar su propio rol
 * ni desactivarse, y un técnico con tickets asignados no puede dejar de serlo (409 del servidor).
 */
@Component({
  selector: 'app-users-page',
  imports: [
    ReactiveFormsModule,
    FieldError,
    Badge,
    ConfirmDialog,
    Icon,
    PageHeader,
    Paginator,
    Alert,
    Empty,
    ErrorState,
    Loading,
    DateTimePipe,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-page-header
      title="Usuarios y roles"
      subtitle="Crea cuentas de administrador, supervisor o cliente y cambia su rol o su estado."
    >
      @if (panel() === null) {
        <button type="button" class="btn btn-primary" (click)="openCreate()">
          <app-icon name="plus" [size]="14" /> Nuevo usuario
        </button>
      }
    </app-page-header>

    @if (notice(); as notice) {
      <app-alert [tone]="notice.tone" class="mb-3 block">{{ notice.text }}</app-alert>
    }

    @switch (panel()?.kind) {
      @case ('create') {
        <form
          data-autofocus
          class="panel mb-4 space-y-4 p-4"
          [formGroup]="createForm"
          (ngSubmit)="create()"
          novalidate
          aria-labelledby="user-create-title"
        >
          <h2 id="user-create-title">Nuevo usuario</h2>
          @if (formError(); as message) {
            <app-alert tone="danger">{{ message }}</app-alert>
          }
          <p class="text-muted text-sm">
            Para crear un técnico usa la pestaña Técnicos: necesita nivel y capacidad.
          </p>
          <div class="grid gap-4 sm:grid-cols-2">
            <div>
              <label class="field-label" for="user-name">Nombre completo</label>
              <input
                id="user-name"
                class="input"
                formControlName="fullName"
                maxlength="120"
                autocomplete="off"
                [attr.aria-invalid]="invalid(createForm.controls.fullName)"
                aria-describedby="user-name-error"
              />
              <app-field-error id="user-name-error" [control]="createForm.controls.fullName" />
            </div>
            <div>
              <label class="field-label" for="user-email">Correo</label>
              <input
                id="user-email"
                type="email"
                class="input"
                formControlName="email"
                maxlength="150"
                autocomplete="off"
                [attr.aria-invalid]="invalid(createForm.controls.email)"
                aria-describedby="user-email-error"
              />
              <app-field-error id="user-email-error" [control]="createForm.controls.email" />
            </div>
            <div>
              <label class="field-label" for="user-password">Contraseña inicial</label>
              <input
                id="user-password"
                type="password"
                class="input"
                formControlName="password"
                maxlength="72"
                autocomplete="new-password"
                [attr.aria-invalid]="invalid(createForm.controls.password)"
                aria-describedby="user-password-reqs user-password-error"
              />
              <ul
                id="user-password-reqs"
                class="mt-2 grid gap-1 text-xs"
                aria-label="Requisitos de la contraseña"
              >
                @for (req of requirements; track req.id) {
                  @let ok = req.test(password());
                  <li
                    class="flex items-center gap-1.5"
                    [class.text-success]="ok"
                    [class.text-muted]="!ok"
                  >
                    <app-icon [name]="ok ? 'check' : 'minus'" [size]="12" />
                    <span>{{ req.label }}</span>
                    <span class="sr-only">{{ ok ? '(cumple)' : '(falta)' }}</span>
                  </li>
                }
              </ul>
              <app-field-error id="user-password-error" [control]="createForm.controls.password" />
            </div>
            <div class="space-y-4">
              <div>
                <label class="field-label" for="user-role">Rol</label>
                <select id="user-role" class="input" formControlName="role">
                  @for (role of creatableRoles; track role) {
                    <option [ngValue]="role">{{ roleName(role) }}</option>
                  }
                </select>
              </div>
              @if (createRole() === 'CUSTOMER') {
                <div>
                  <label class="field-label" for="user-customer">Cliente</label>
                  <select
                    id="user-customer"
                    class="input"
                    formControlName="customerId"
                    [attr.aria-invalid]="invalid(createForm.controls.customerId)"
                    aria-describedby="user-customer-error"
                  >
                    <option [ngValue]="null">Selecciona un cliente</option>
                    @for (customer of customers.items(); track customer.id) {
                      <option [ngValue]="customer.id">{{ customer.name }}</option>
                    }
                  </select>
                  <app-field-error
                    id="user-customer-error"
                    [control]="createForm.controls.customerId"
                  />
                </div>
              }
            </div>
          </div>
          <div class="flex justify-end gap-2">
            <button type="button" class="btn btn-secondary" (click)="closePanel()">Cancelar</button>
            <button type="submit" class="btn btn-primary" [disabled]="busy()">
              {{ busy() ? 'Creando…' : 'Crear usuario' }}
            </button>
          </div>
        </form>
      }
      @case ('role') {
        @if (panelUser(); as user) {
          <form
            data-autofocus
            class="panel mb-4 space-y-4 p-4"
            [formGroup]="roleForm"
            (ngSubmit)="changeRole(user)"
            novalidate
            aria-labelledby="user-role-title"
          >
            <h2 id="user-role-title">Cambiar el rol de {{ user.fullName }}</h2>
            @if (formError(); as message) {
              <app-alert tone="danger">{{ message }}</app-alert>
            }
            <p class="text-muted text-sm">
              Rol actual: {{ roleName(user.role) }}. Al cambiarlo se cierran sus sesiones.
              @if (user.role === 'TECHNICIAN') {
                Si tiene tickets asignados, reasígnalos primero.
              }
            </p>
            <div class="grid gap-4 sm:grid-cols-3">
              <div>
                <label class="field-label" for="role-new">Nuevo rol</label>
                <select id="role-new" class="input" formControlName="role">
                  @for (role of roles; track role) {
                    <option [ngValue]="role">{{ roleName(role) }}</option>
                  }
                </select>
              </div>
              @if (newRole() === 'CUSTOMER') {
                <div class="sm:col-span-2">
                  <label class="field-label" for="role-customer">
                    Cliente{{ user.customerId === null ? '' : ' (opcional: hoy ' + user.customerName + ')' }}
                  </label>
                  <select
                    id="role-customer"
                    class="input"
                    formControlName="customerId"
                    [attr.aria-invalid]="invalid(roleForm.controls.customerId)"
                    aria-describedby="role-customer-error"
                  >
                    <option [ngValue]="null">
                      {{ user.customerId === null ? 'Selecciona un cliente' : 'Mantener el actual' }}
                    </option>
                    @for (customer of customers.items(); track customer.id) {
                      <option [ngValue]="customer.id">{{ customer.name }}</option>
                    }
                  </select>
                  <app-field-error
                    id="role-customer-error"
                    [control]="roleForm.controls.customerId"
                  />
                </div>
              }
              @if (newRole() === 'TECHNICIAN') {
                <div>
                  <label class="field-label" for="role-level">Nivel de soporte</label>
                  <select id="role-level" class="input" formControlName="supportLevel">
                    @for (level of levels; track level) {
                      <option [ngValue]="level">Nivel {{ level }}</option>
                    }
                  </select>
                </div>
                <div>
                  <label class="field-label" for="role-capacity">Capacidad máxima</label>
                  <input
                    id="role-capacity"
                    type="number"
                    class="input"
                    formControlName="maxCapacity"
                    min="1"
                    max="100"
                    step="1"
                    [attr.aria-invalid]="invalid(roleForm.controls.maxCapacity)"
                    aria-describedby="role-capacity-error"
                  />
                  <app-field-error
                    id="role-capacity-error"
                    [control]="roleForm.controls.maxCapacity"
                  />
                </div>
              }
            </div>
            <div class="flex justify-end gap-2">
              <button type="button" class="btn btn-secondary" (click)="closePanel()">
                Cancelar
              </button>
              <button type="submit" class="btn btn-primary" [disabled]="busy()">
                {{ busy() ? 'Guardando…' : 'Cambiar rol' }}
              </button>
            </div>
          </form>
        }
      }
      @case ('customer') {
        @if (panelUser(); as user) {
          <form
            data-autofocus
            class="panel mb-4 space-y-4 p-4"
            [formGroup]="customerForm"
            (ngSubmit)="changeCustomer(user)"
            novalidate
            aria-labelledby="user-customer-title"
          >
            <h2 id="user-customer-title">Cambiar el cliente de {{ user.fullName }}</h2>
            @if (formError(); as message) {
              <app-alert tone="danger">{{ message }}</app-alert>
            }
            <div class="max-w-md">
              <label class="field-label" for="customer-new">Cliente</label>
              <select
                id="customer-new"
                class="input"
                formControlName="customerId"
                [attr.aria-invalid]="invalid(customerForm.controls.customerId)"
                aria-describedby="customer-new-error"
              >
                <option [ngValue]="null">Selecciona un cliente</option>
                @for (customer of customers.items(); track customer.id) {
                  <option [ngValue]="customer.id">{{ customer.name }}</option>
                }
              </select>
              <app-field-error
                id="customer-new-error"
                [control]="customerForm.controls.customerId"
              />
            </div>
            <div class="flex justify-end gap-2">
              <button type="button" class="btn btn-secondary" (click)="closePanel()">
                Cancelar
              </button>
              <button type="submit" class="btn btn-primary" [disabled]="busy()">
                {{ busy() ? 'Guardando…' : 'Cambiar cliente' }}
              </button>
            </div>
          </form>
        }
      }
    }

    <form
      class="mb-3 flex flex-wrap items-end gap-3"
      [formGroup]="filters"
      (ngSubmit)="search()"
      role="search"
      aria-label="Filtrar usuarios"
    >
      <div class="min-w-56 flex-1">
        <label class="field-label" for="filter-q">Buscar por nombre o correo</label>
        <input id="filter-q" type="search" class="input" formControlName="q" maxlength="100" />
      </div>
      <div>
        <label class="field-label" for="filter-role">Rol</label>
        <select id="filter-role" class="input" formControlName="role">
          <option [ngValue]="null">Todos</option>
          @for (role of roles; track role) {
            <option [ngValue]="role">{{ roleName(role) }}</option>
          }
        </select>
      </div>
      <div>
        <label class="field-label" for="filter-active">Estado</label>
        <select id="filter-active" class="input" formControlName="active">
          <option [ngValue]="null">Todos</option>
          <option [ngValue]="true">Activos</option>
          <option [ngValue]="false">Inactivos</option>
        </select>
      </div>
      <button type="submit" class="btn btn-secondary">
        <app-icon name="search" [size]="14" /> Buscar
      </button>
    </form>

    @if (list.error(); as error) {
      <app-error-state [message]="error.message" (retry)="list.reload()" />
    } @else if (list.loading() && !list.loaded()) {
      <app-loading variant="table" label="Cargando usuarios…" />
    } @else if (list.items().length === 0) {
      <app-empty title="No hay usuarios con esos filtros" icon="users" />
    } @else {
      <div class="panel overflow-x-auto" [attr.aria-busy]="list.loading()">
        <table class="data-table">
          <caption class="sr-only">
            Usuarios
          </caption>
          <thead>
            <tr>
              <th scope="col">Nombre</th>
              <th scope="col">Correo</th>
              <th scope="col">Rol</th>
              <th scope="col">Cliente</th>
              <th scope="col">Estado</th>
              <th scope="col">Creado</th>
              <th scope="col"><span class="sr-only">Acciones</span></th>
            </tr>
          </thead>
          <tbody>
            @for (user of list.items(); track user.id) {
              @let isSelf = user.id === myId();
              <tr>
                <td class="font-medium">
                  {{ user.fullName }}
                  @if (isSelf) {
                    <span class="text-muted text-xs">(tú)</span>
                  }
                </td>
                <td>{{ user.email }}</td>
                <td><app-badge kind="role" [value]="user.role" /></td>
                <td>{{ user.customerName || '—' }}</td>
                <td>
                  <app-badge [custom]="user.active ? activeMeta : inactiveMeta" />
                </td>
                <td>{{ user.createdAt | dateTime: false }}</td>
                <td class="text-right whitespace-nowrap">
                  @if (isSelf) {
                    <span class="text-muted text-xs">Tu propia cuenta</span>
                  } @else {
                    <button
                      type="button"
                      class="btn btn-ghost"
                      [attr.aria-label]="'Cambiar el rol de ' + user.fullName"
                      (click)="openRole(user)"
                    >
                      Rol
                    </button>
                    @if (user.role === 'CUSTOMER') {
                      <button
                        type="button"
                        class="btn btn-ghost"
                        [attr.aria-label]="'Cambiar el cliente de ' + user.fullName"
                        (click)="openCustomer(user)"
                      >
                        Cliente
                      </button>
                    }
                    @if (user.active) {
                      <button
                        type="button"
                        class="btn btn-ghost text-danger"
                        [attr.aria-label]="'Desactivar a ' + user.fullName"
                        (click)="toDeactivate.set(user)"
                      >
                        Desactivar
                      </button>
                    } @else {
                      <button
                        type="button"
                        class="btn btn-ghost"
                        [attr.aria-label]="'Activar a ' + user.fullName"
                        [disabled]="busy()"
                        (click)="setActive(user, true)"
                      >
                        Activar
                      </button>
                    }
                  }
                </td>
              </tr>
            }
          </tbody>
        </table>
      </div>
      <app-paginator
        [page]="list.page()"
        [size]="list.size"
        [total]="list.total()"
        (pageChange)="list.goTo($event)"
      />
    }

    <app-confirm-dialog
      [open]="toDeactivate() !== null"
      title="Desactivar usuario"
      confirmLabel="Desactivar"
      [danger]="true"
      [busy]="busy()"
      (confirmed)="confirmDeactivate()"
      (closed)="toDeactivate.set(null)"
    >
      ¿Desactivar la cuenta de <strong>{{ toDeactivate()?.fullName }}</strong>? Se cierran sus
      sesiones y no podrá ingresar hasta que la actives de nuevo.
    </app-confirm-dialog>
  `,
})
export class UsersPage implements OnInit {
  private readonly api = inject(AdministrationApi);
  private readonly session = inject(SessionService);
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef);
  private readonly injector = inject(Injector);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly list = new PagedList<AdminUser, UserFilters>(
    (filters, page, size) => this.api.users(filters, { page, size }),
    20,
    this.destroyRef,
  );
  /** Clientes activos para los selectores. */
  protected readonly customers = new AdminList(() => this.api.customers(), this.destroyRef);

  protected readonly roles = ROLES;
  protected readonly creatableRoles = CREATABLE_ROLES;
  protected readonly levels = SUPPORT_LEVELS;
  protected readonly requirements = PASSWORD_REQUIREMENTS;
  protected readonly roleName = roleLabel;
  protected readonly invalid = isInvalid;
  protected readonly activeMeta = { label: 'Activo', tone: 'success', icon: 'check' } as const;
  protected readonly inactiveMeta = { label: 'Inactivo', tone: 'neutral', icon: 'lock' } as const;

  protected readonly myId = computed(() => this.session.profile()?.id ?? null);
  protected readonly panel = signal<Panel | null>(null);
  protected readonly panelUser = computed(() => {
    const panel = this.panel();
    return panel && panel.kind !== 'create' ? panel.user : null;
  });
  protected readonly busy = signal(false);
  protected readonly notice = signal<Notice | null>(null);
  protected readonly formError = signal<string | null>(null);
  protected readonly toDeactivate = signal<AdminUser | null>(null);

  protected readonly filters = new FormGroup({
    q: new FormControl('', { nonNullable: true }),
    role: new FormControl<RoleName | null>(null),
    active: new FormControl<boolean | null>(null),
  });

  protected readonly createForm = new FormGroup({
    fullName: new FormControl('', {
      nonNullable: true,
      validators: textRule('El nombre', { required: true, max: 120, noNull: true }),
    }),
    email: new FormControl('', {
      nonNullable: true,
      validators: textRule('El correo', {
        required: true,
        max: 150,
        pattern: EMAIL_STRICT,
        patternMessage: 'El correo no tiene un formato válido.',
      }),
    }),
    password: new FormControl('', { nonNullable: true, validators: passwordPolicy() }),
    role: new FormControl<CreatableRole>('CUSTOMER', { nonNullable: true }),
    customerId: new FormControl<number | null>(null),
  });

  protected readonly roleForm = new FormGroup({
    role: new FormControl<RoleName>('CUSTOMER', { nonNullable: true }),
    customerId: new FormControl<number | null>(null),
    supportLevel: new FormControl<number>(1, { nonNullable: true }),
    maxCapacity: new FormControl<number | null>(5, {
      validators: numberRule('La capacidad', { integer: true, min: 1, max: 100 }),
    }),
  });

  protected readonly customerForm = new FormGroup({
    customerId: new FormControl<number | null>(null, {
      validators: numberRule('El cliente', { required: true, integer: true, min: 1 }),
    }),
  });

  protected readonly password = toSignal(this.createForm.controls.password.valueChanges, {
    initialValue: '',
  });
  protected readonly createRole = toSignal(this.createForm.controls.role.valueChanges, {
    initialValue: 'CUSTOMER' as CreatableRole,
  });
  protected readonly newRole = toSignal(this.roleForm.controls.role.valueChanges, {
    initialValue: 'CUSTOMER' as RoleName,
  });

  constructor() {
    // Rol y estado filtran al cambiar; el texto, al buscar (Enter o botón).
    this.filters.controls.role.valueChanges.pipe(takeUntilDestroyed()).subscribe(() => this.search());
    this.filters.controls.active.valueChanges
      .pipe(takeUntilDestroyed())
      .subscribe(() => this.search());
    // El cliente solo es obligatorio para crear un usuario CUSTOMER.
    this.createForm.controls.role.valueChanges
      .pipe(takeUntilDestroyed())
      .subscribe((role) => this.requireCustomer(this.createForm.controls.customerId, role === 'CUSTOMER'));
    // Al pasar a CUSTOMER, el cliente es obligatorio si el usuario todavía no tiene uno.
    this.roleForm.controls.role.valueChanges.pipe(takeUntilDestroyed()).subscribe((role) => {
      const user = this.panelUser();
      this.requireCustomer(
        this.roleForm.controls.customerId,
        role === 'CUSTOMER' && user?.customerId === null,
      );
    });
  }

  ngOnInit(): void {
    this.search();
    this.customers.load();
  }

  protected search(): void {
    const { q, role, active } = this.filters.getRawValue();
    this.list.load({ q, role, active });
  }

  protected openCreate(): void {
    this.createForm.reset({
      fullName: '',
      email: '',
      password: '',
      role: 'CUSTOMER',
      customerId: null,
    });
    this.requireCustomer(this.createForm.controls.customerId, true);
    this.open({ kind: 'create' });
  }

  protected openRole(user: AdminUser): void {
    this.open({ kind: 'role', user });
    this.roleForm.reset({ role: user.role, customerId: null, supportLevel: 1, maxCapacity: 5 });
  }

  protected openCustomer(user: AdminUser): void {
    this.customerForm.reset({ customerId: user.customerId });
    this.open({ kind: 'customer', user });
  }

  protected closePanel(): void {
    this.panel.set(null);
    this.formError.set(null);
  }

  protected create(): void {
    if (this.busy()) return;
    if (this.createForm.invalid) {
      focusFirstInvalid(this.createForm, this.host.nativeElement);
      return;
    }
    const value = this.createForm.getRawValue();
    const fullName = value.fullName.trim();
    this.run(
      this.api.createUser({
        fullName,
        email: value.email.trim().toLowerCase(),
        password: value.password,
        role: value.role,
        customerId: value.role === 'CUSTOMER' ? value.customerId : null,
      }),
      `Se creó la cuenta de ${fullName}.`,
      (error) => showFormError(this.createForm, error, this.formError),
    );
  }

  protected changeRole(user: AdminUser): void {
    if (this.busy()) return;
    if (this.roleForm.invalid) {
      focusFirstInvalid(this.roleForm, this.host.nativeElement);
      return;
    }
    const value = this.roleForm.getRawValue();
    if (value.role === user.role) {
      this.formError.set(`${user.fullName} ya tiene el rol ${roleLabel(user.role)}.`);
      return;
    }
    const technician = value.role === 'TECHNICIAN';
    this.run(
      this.api.changeRole(user.id, {
        role: value.role,
        customerId: value.role === 'CUSTOMER' ? value.customerId : null,
        supportLevel: technician ? toNumber(value.supportLevel) : null,
        maxCapacity: technician && value.maxCapacity !== null ? toNumber(value.maxCapacity) : null,
      }),
      `${user.fullName} ahora es ${roleLabel(value.role)}.`,
      (error) => showFormError(this.roleForm, error, this.formError),
    );
  }

  protected changeCustomer(user: AdminUser): void {
    const customerId = this.customerForm.controls.customerId.value;
    if (this.busy()) return;
    if (this.customerForm.invalid || customerId === null) {
      focusFirstInvalid(this.customerForm, this.host.nativeElement);
      return;
    }
    this.run(
      this.api.changeCustomer(user.id, customerId),
      `Se cambió el cliente de ${user.fullName}.`,
      (error) => showFormError(this.customerForm, error, this.formError),
    );
  }

  protected setActive(user: AdminUser, active: boolean): void {
    this.run(
      this.api.setActive(user.id, active),
      active ? `Se activó la cuenta de ${user.fullName}.` : `Se desactivó la cuenta de ${user.fullName}.`,
    );
  }

  protected confirmDeactivate(): void {
    const user = this.toDeactivate();
    if (!user) return;
    this.setActive(user, false);
    this.toDeactivate.set(null);
  }

  /**
   * Una escritura a la vez. Con `failed` el error va al formulario abierto; sin él, arriba de la
   * lista. Un 409 (p. ej. técnico con tickets asignados) muestra el detalle y recarga.
   */
  private run(
    operation: Observable<unknown>,
    success: string,
    failed?: (error: AppError) => void,
  ): void {
    if (this.busy()) return;
    this.busy.set(true);
    this.notice.set(null);
    this.formError.set(null);
    operation.pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: () => {
        this.busy.set(false);
        this.closePanel();
        this.notice.set({ tone: 'success', text: success });
        this.list.reload();
      },
      error: (e: unknown) => {
        this.busy.set(false);
        const error = toAppError(e);
        if (failed) failed(error);
        else this.notice.set({ tone: 'danger', text: error.message });
        if (error.status === 409) this.list.reload();
      },
    });
  }

  private requireCustomer(control: FormControl<number | null>, required: boolean): void {
    control.setValidators(
      required ? numberRule('El cliente', { required: true, integer: true, min: 1 }) : null,
    );
    control.updateValueAndValidity({ emitEvent: false });
  }

  private open(panel: Panel): void {
    this.notice.set(null);
    this.formError.set(null);
    this.panel.set(panel);
    focusOpenForm(this.host.nativeElement, this.injector);
  }
}
