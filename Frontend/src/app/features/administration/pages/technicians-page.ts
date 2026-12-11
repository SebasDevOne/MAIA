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
import { AppError } from '@core/http/app-error';
import { EnumMeta } from '@shared/domain/labels';
import { FieldError, isInvalid } from '@shared/forms/field-error';
import { focusFirstInvalid } from '@shared/forms/server-errors';
import { EMAIL_STRICT, numberRule, textRule } from '@shared/forms/validators';
import { Badge } from '@shared/ui/badge';
import { ConfirmDialog } from '@shared/ui/confirm-dialog';
import { Icon } from '@shared/ui/icon';
import { PageHeader } from '@shared/ui/page-header';
import { Alert, Empty, ErrorState, Loading } from '@shared/ui/view-state';
import { TechnicianSkills } from '../components/technician-skills';
import { AdminList } from '../data-access/admin-list';
import { AdministrationApi } from '../data-access/administration.api';
import {
  focusOpenForm,
  PERSON_NAME,
  PERSON_NAME_MESSAGE,
  PHONE,
  PHONE_MESSAGE,
  showFormError,
  technicianPassword,
  toNumber,
  trimOrNull,
} from '../forms/admin-validators';
import { SUPPORT_LEVELS, Technician } from '../models/admin.models';

/** Técnicos (HU-06): cuenta con rol TECHNICIAN, nivel de soporte, capacidad y especialidades. */
@Component({
  selector: 'app-technicians-page',
  imports: [
    ReactiveFormsModule,
    FieldError,
    Badge,
    ConfirmDialog,
    Icon,
    PageHeader,
    Alert,
    Empty,
    ErrorState,
    Loading,
    TechnicianSkills,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-page-header
      title="Técnicos"
      subtitle="El agente asigna tickets a técnicos activos, disponibles y con cupo."
    >
      @if (editing() === null) {
        <button type="button" class="btn btn-primary" (click)="openNew()">
          <app-icon name="plus" [size]="14" /> Nuevo técnico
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
        aria-labelledby="technician-form-title"
      >
        <h2 id="technician-form-title">
          {{ editing() === 'new' ? 'Nuevo técnico' : 'Editar técnico' }}
        </h2>
        @if (formError(); as message) {
          <app-alert tone="danger">{{ message }}</app-alert>
        }
        <div class="grid gap-4 sm:grid-cols-2">
          <div>
            <label class="field-label" for="tech-name">Nombre completo</label>
            <input
              id="tech-name"
              class="input"
              formControlName="fullName"
              maxlength="120"
              autocomplete="off"
              [attr.aria-invalid]="invalid(form.controls.fullName)"
              aria-describedby="tech-name-error"
            />
            <app-field-error id="tech-name-error" [control]="form.controls.fullName" />
          </div>
          <div>
            <label class="field-label" for="tech-email">Correo</label>
            <input
              id="tech-email"
              type="email"
              class="input"
              formControlName="email"
              maxlength="150"
              autocomplete="off"
              [attr.aria-invalid]="invalid(form.controls.email)"
              aria-describedby="tech-email-error"
            />
            <app-field-error id="tech-email-error" [control]="form.controls.email" />
          </div>
          <div>
            <label class="field-label" for="tech-phone">Teléfono (opcional)</label>
            <input
              id="tech-phone"
              type="tel"
              class="input"
              formControlName="phone"
              maxlength="20"
              autocomplete="off"
              [attr.aria-invalid]="invalid(form.controls.phone)"
              aria-describedby="tech-phone-error"
            />
            <app-field-error id="tech-phone-error" [control]="form.controls.phone" />
          </div>
          @if (editing() === 'new') {
            <div>
              <label class="field-label" for="tech-password">Contraseña inicial</label>
              <input
                id="tech-password"
                type="password"
                class="input"
                formControlName="password"
                maxlength="72"
                autocomplete="new-password"
                [attr.aria-invalid]="invalid(form.controls.password)"
                aria-describedby="tech-password-hint tech-password-error"
              />
              <p id="tech-password-hint" class="text-muted mt-1 text-xs">
                De 8 a 72 caracteres, con al menos una letra y un número.
              </p>
              <app-field-error id="tech-password-error" [control]="form.controls.password" />
            </div>
          }
          <div>
            <label class="field-label" for="tech-level">Nivel de soporte</label>
            <select
              id="tech-level"
              class="input"
              formControlName="supportLevel"
              [attr.aria-invalid]="invalid(form.controls.supportLevel)"
              aria-describedby="tech-level-error"
            >
              @for (level of levels; track level) {
                <option [ngValue]="level">Nivel {{ level }}</option>
              }
            </select>
            <app-field-error id="tech-level-error" [control]="form.controls.supportLevel" />
          </div>
          <div>
            <label class="field-label" for="tech-capacity">Capacidad máxima de tickets</label>
            <input
              id="tech-capacity"
              type="number"
              class="input"
              formControlName="maxCapacity"
              min="1"
              max="100"
              step="1"
              [attr.aria-invalid]="invalid(form.controls.maxCapacity)"
              aria-describedby="tech-capacity-error"
            />
            <app-field-error id="tech-capacity-error" [control]="form.controls.maxCapacity" />
          </div>
          @if (editing() !== 'new') {
            <div class="flex items-center gap-2 sm:col-span-2">
              <input
                id="tech-available"
                type="checkbox"
                class="size-4"
                formControlName="available"
              />
              <label for="tech-available" class="text-sm">
                Disponible para recibir tickets nuevos
              </label>
            </div>
          }
        </div>
        <div class="flex justify-end gap-2">
          <button type="button" class="btn btn-secondary" (click)="close()">Cancelar</button>
          <button type="submit" class="btn btn-primary" [disabled]="list.busy()">
            {{ list.busy() ? 'Guardando…' : 'Guardar' }}
          </button>
        </div>
      </form>
    }

    @if (skillsOf(); as technician) {
      <app-technician-skills [technician]="technician" (closed)="skillsOf.set(null)" />
    }

    @if (list.error(); as error) {
      <app-error-state [message]="error.message" (retry)="list.load()" />
    } @else if (list.loading() && !list.loaded()) {
      <app-loading variant="table" label="Cargando técnicos…" />
    } @else if (list.items().length === 0) {
      <app-empty title="No hay técnicos activos" icon="wrench" />
    } @else {
      <div class="panel overflow-x-auto" [attr.aria-busy]="list.loading()">
        <table class="data-table">
          <caption class="sr-only">
            Técnicos activos
          </caption>
          <thead>
            <tr>
              <th scope="col">Nombre</th>
              <th scope="col">Correo</th>
              <th scope="col">Teléfono</th>
              <th scope="col">Nivel</th>
              <th scope="col">Capacidad</th>
              <th scope="col">Disponibilidad</th>
              <th scope="col"><span class="sr-only">Acciones</span></th>
            </tr>
          </thead>
          <tbody>
            @for (technician of list.items(); track technician.userId) {
              <tr>
                <td class="font-medium">{{ technician.fullName }}</td>
                <td>{{ technician.email }}</td>
                <td>{{ technician.phone || '—' }}</td>
                <td>{{ technician.supportLevel }}</td>
                <td>{{ technician.maxCapacity }}</td>
                <td>
                  <app-badge [custom]="availability(technician.available)" />
                </td>
                <td class="text-right whitespace-nowrap">
                  <button
                    type="button"
                    class="btn btn-ghost"
                    [attr.aria-label]="'Especialidades de ' + technician.fullName"
                    (click)="skillsOf.set(technician)"
                  >
                    Especialidades
                  </button>
                  <button
                    type="button"
                    class="btn btn-ghost"
                    [attr.aria-label]="'Editar ' + technician.fullName"
                    (click)="openEdit(technician)"
                  >
                    Editar
                  </button>
                  <button
                    type="button"
                    class="btn btn-ghost text-danger"
                    [attr.aria-label]="'Desactivar ' + technician.fullName"
                    (click)="toDeactivate.set(technician)"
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
      title="Desactivar técnico"
      confirmLabel="Desactivar"
      [danger]="true"
      [busy]="list.busy()"
      (confirmed)="deactivate()"
      (closed)="toDeactivate.set(null)"
    >
      ¿Desactivar a <strong>{{ toDeactivate()?.fullName }}</strong>? No podrá ingresar. No se
      puede si tiene tickets asignados: reasígnalos primero. Lo puedes reactivar en Inactivos.
    </app-confirm-dialog>
  `,
})
export class TechniciansPage implements OnInit {
  private readonly api = inject(AdministrationApi);
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef);
  private readonly injector = inject(Injector);

  protected readonly list = new AdminList(() => this.api.technicians(), inject(DestroyRef));
  protected readonly levels = SUPPORT_LEVELS;
  protected readonly invalid = isInvalid;
  protected readonly editing = signal<Technician | 'new' | null>(null);
  protected readonly formError = signal<string | null>(null);
  protected readonly toDeactivate = signal<Technician | null>(null);
  protected readonly skillsOf = signal<Technician | null>(null);

  protected readonly form = new FormGroup({
    fullName: new FormControl('', {
      nonNullable: true,
      validators: textRule('El nombre', {
        required: true,
        max: 120,
        pattern: PERSON_NAME,
        patternMessage: PERSON_NAME_MESSAGE,
      }),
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
    phone: new FormControl('', {
      nonNullable: true,
      validators: textRule('El teléfono', { max: 20, pattern: PHONE, patternMessage: PHONE_MESSAGE }),
    }),
    password: new FormControl('', { nonNullable: true }),
    supportLevel: new FormControl<number>(1, {
      nonNullable: true,
      validators: numberRule('El nivel de soporte', {
        required: true,
        integer: true,
        min: 1,
        max: 3,
      }),
    }),
    maxCapacity: new FormControl<number | null>(5, {
      validators: numberRule('La capacidad', { required: true, integer: true, min: 1, max: 100 }),
    }),
    available: new FormControl(true, { nonNullable: true }),
  });

  ngOnInit(): void {
    this.list.load();
  }

  protected availability(available: boolean): EnumMeta {
    return available
      ? { label: 'Disponible', tone: 'success', icon: 'check' }
      : { label: 'No disponible', tone: 'neutral', icon: 'minus' };
  }

  protected openNew(): void {
    this.form.controls.password.setValidators(technicianPassword());
    this.form.reset({
      fullName: '',
      email: '',
      phone: '',
      password: '',
      supportLevel: 1,
      maxCapacity: 5,
      available: true,
    });
    this.open('new');
  }

  protected openEdit(technician: Technician): void {
    this.form.controls.password.clearValidators();
    this.form.reset({
      fullName: technician.fullName,
      email: technician.email,
      phone: technician.phone ?? '',
      password: '',
      supportLevel: technician.supportLevel,
      maxCapacity: technician.maxCapacity,
      available: technician.available,
    });
    this.open(technician);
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
    const common = {
      fullName: value.fullName.trim(),
      email: value.email.trim().toLowerCase(),
      phone: trimOrNull(value.phone),
      supportLevel: toNumber(value.supportLevel),
      maxCapacity: toNumber(value.maxCapacity),
    };
    this.formError.set(null);
    const failed = (error: AppError) =>
      showFormError(this.form, error, this.formError);
    if (editing === 'new') {
      this.list.run(this.api.createTechnician({ ...common, password: value.password }), {
        success: `Se creó el técnico ${common.fullName}. Agrégale especialidades.`,
        done: (created) => {
          this.close();
          this.skillsOf.set(created);
        },
        failed,
      });
    } else {
      // El PUT reemplaza todo: se envía siempre "available" para no dejarlo no disponible.
      this.list.run(
        this.api.updateTechnician(editing.userId, { ...common, available: value.available }),
        {
          success: `Se guardó ${common.fullName}.`,
          done: () => this.close(),
          failed,
        },
      );
    }
  }

  protected deactivate(): void {
    const technician = this.toDeactivate();
    if (!technician) return;
    if (this.skillsOf()?.userId === technician.userId) this.skillsOf.set(null);
    this.list.run(this.api.deactivateTechnician(technician.userId), {
      success: `Se desactivó a ${technician.fullName}.`,
    });
    this.toDeactivate.set(null);
  }

  private open(target: Technician | 'new'): void {
    this.list.clearNotice();
    this.formError.set(null);
    this.editing.set(target);
    focusOpenForm(this.host.nativeElement, this.injector);
  }
}
