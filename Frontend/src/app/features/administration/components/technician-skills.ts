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
  templateUrl: './technician-skills.html'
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
