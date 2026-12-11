import {
  ChangeDetectionStrategy,
  Component,
  computed,
  DestroyRef,
  effect,
  inject,
  input,
  output,
  signal,
  untracked,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { ConfirmDialog } from '@shared/ui/confirm-dialog';
import { Alert, Empty, ErrorState, Loading } from '@shared/ui/view-state';
import { AdminList } from '../data-access/admin-list';
import { AdministrationApi } from '../data-access/administration.api';
import { SKILL_LEVELS, Technician, TechnicianSkill } from '../models/admin.models';

/**
 * Especialidades de un técnico: una por categoría, con nivel de 1 a 5. Guardar una categoría que
 * ya tiene especialidad solo cambia su nivel (el PUT es idempotente por categoría).
 */
@Component({
  selector: 'app-technician-skills',
  imports: [ReactiveFormsModule, ConfirmDialog, Alert, Empty, ErrorState, Loading],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="panel mb-4 space-y-4 p-4" aria-labelledby="skills-title">
      <div class="flex flex-wrap items-start justify-between gap-2">
        <div>
          <h2 id="skills-title">Especialidades de {{ technician().fullName }}</h2>
          <p class="text-muted text-sm">
            El agente prefiere técnicos con especialidad en la categoría del ticket.
          </p>
        </div>
        <button type="button" class="btn btn-secondary" (click)="closed.emit()">Cerrar</button>
      </div>

      @if (skills.notice(); as notice) {
        <app-alert [tone]="notice.tone">{{ notice.text }}</app-alert>
      }

      <form
        class="flex flex-wrap items-end gap-3"
        [formGroup]="form"
        (ngSubmit)="save()"
        novalidate
      >
        <div class="min-w-48 flex-1">
          <label class="field-label" for="skill-category">Categoría</label>
          <select id="skill-category" class="input" formControlName="categoryId">
            <option [ngValue]="null">Selecciona una categoría</option>
            @for (category of categories.items(); track category.id) {
              <option [ngValue]="category.id">
                {{ category.name }}{{ hasSkill(category.id) ? ' (ya asignada)' : '' }}
              </option>
            }
          </select>
        </div>
        <div>
          <label class="field-label" for="skill-level">Nivel</label>
          <select id="skill-level" class="input" formControlName="skillLevel">
            @for (level of levels; track level) {
              <option [ngValue]="level">{{ level }}</option>
            }
          </select>
        </div>
        <button
          type="submit"
          class="btn btn-primary"
          [disabled]="skills.busy() || form.invalid"
        >
          {{ isUpdate() ? 'Cambiar nivel' : 'Agregar' }}
        </button>
      </form>
      @if (categories.error(); as error) {
        <p class="text-danger text-xs">No se pudieron cargar las categorías: {{ error.message }}</p>
      }

      @if (skills.error(); as error) {
        <app-error-state [message]="error.message" (retry)="skills.load()" />
      } @else if (skills.loading() && !skills.loaded()) {
        <app-loading label="Cargando especialidades…" />
      } @else if (skills.items().length === 0) {
        <app-empty title="Sin especialidades" hint="Agrega al menos una categoría." icon="wrench" />
      } @else {
        <table class="data-table">
          <caption class="sr-only">
            Especialidades de {{ technician().fullName }}
          </caption>
          <thead>
            <tr>
              <th scope="col">Categoría</th>
              <th scope="col">Nivel</th>
              <th scope="col"><span class="sr-only">Acciones</span></th>
            </tr>
          </thead>
          <tbody>
            @for (skill of skills.items(); track skill.categoryId) {
              <tr>
                <td>{{ skill.categoryName }}</td>
                <td>{{ skill.skillLevel }} de 5</td>
                <td class="text-right whitespace-nowrap">
                  <button
                    type="button"
                    class="btn btn-ghost"
                    [attr.aria-label]="'Cambiar nivel de ' + skill.categoryName"
                    (click)="edit(skill)"
                  >
                    Cambiar nivel
                  </button>
                  <button
                    type="button"
                    class="btn btn-ghost text-danger"
                    [attr.aria-label]="'Quitar ' + skill.categoryName"
                    (click)="toRemove.set(skill)"
                  >
                    Quitar
                  </button>
                </td>
              </tr>
            }
          </tbody>
        </table>
      }
    </section>

    <app-confirm-dialog
      [open]="toRemove() !== null"
      title="Quitar especialidad"
      confirmLabel="Quitar"
      [danger]="true"
      [busy]="skills.busy()"
      (confirmed)="remove()"
      (closed)="toRemove.set(null)"
    >
      ¿Quitar la especialidad <strong>{{ toRemove()?.categoryName }}</strong> de
      {{ technician().fullName }}?
    </app-confirm-dialog>
  `,
})
export class TechnicianSkills {
  private readonly api = inject(AdministrationApi);
  private readonly destroyRef = inject(DestroyRef);

  readonly technician = input.required<Technician>();
  readonly closed = output();

  protected readonly levels = SKILL_LEVELS;
  protected readonly skills = new AdminList(
    () => this.api.skills(this.technician().userId),
    this.destroyRef,
  );
  protected readonly categories = new AdminList(() => this.api.categories(), this.destroyRef);
  protected readonly toRemove = signal<TechnicianSkill | null>(null);

  protected readonly form = new FormGroup({
    categoryId: new FormControl<number | null>(null, Validators.required),
    skillLevel: new FormControl<number>(3, { nonNullable: true }),
  });

  private readonly selected = signal<number | null>(null);
  protected readonly isUpdate = computed(() => {
    const id = this.selected();
    return id !== null && this.skills.items().some((s) => s.categoryId === id);
  });

  constructor() {
    this.categories.load();
    effect(() => {
      this.technician();
      untracked(() => {
        this.form.reset({ categoryId: null, skillLevel: 3 });
        this.skills.clearNotice();
        this.skills.load();
      });
    });
    this.form.controls.categoryId.valueChanges
      .pipe(takeUntilDestroyed())
      .subscribe((id) => this.selected.set(id));
  }

  protected hasSkill(categoryId: number): boolean {
    return this.skills.items().some((s) => s.categoryId === categoryId);
  }

  protected edit(skill: TechnicianSkill): void {
    this.form.reset({ categoryId: skill.categoryId, skillLevel: skill.skillLevel });
  }

  protected save(): void {
    const { categoryId, skillLevel } = this.form.getRawValue();
    if (categoryId === null || this.skills.busy()) return;
    const name = this.categories.items().find((c) => c.id === categoryId)?.name ?? 'la categoría';
    this.skills.run(this.api.saveSkill(this.technician().userId, categoryId, skillLevel), {
      success: `Se guardó ${name} con nivel ${skillLevel}.`,
      done: () => this.form.reset({ categoryId: null, skillLevel: 3 }),
    });
  }

  protected remove(): void {
    const skill = this.toRemove();
    if (!skill) return;
    this.skills.run(this.api.removeSkill(skill.technicianId, skill.categoryId), {
      success: `Se quitó ${skill.categoryName}.`,
    });
    this.toRemove.set(null);
  }
}
