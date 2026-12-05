import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  inject,
  OnInit,
  signal,
} from '@angular/core';
import { toAppError, AppError } from '@core/http/app-error';
import { PageHeader } from '@shared/ui/page-header';
import { Alert, Empty, ErrorState, Loading } from '@shared/ui/view-state';
import { Subscription } from 'rxjs';
import { SettingForm } from '../components/setting-form';
import { AgentService } from '../data-access/agent.service';
import { AgentSetting } from '../models/agent.models';

@Component({
  selector: 'app-agent-settings-page',
  imports: [PageHeader, Alert, Empty, ErrorState, Loading, SettingForm],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-page-header
      title="Ajustes del agente"
      subtitle="Los cambios se aplican al guardar cada parámetro."
    >
      <button
        type="button"
        class="btn btn-secondary"
        (click)="load()"
        [disabled]="loading() || saving() !== null"
      >
        Actualizar
      </button>
    </app-page-header>
    @if (error(); as error) {
      <app-error-state [message]="error.message" (retry)="load()" />
    } @else if (loading()) {
      <app-loading variant="block" label="Cargando ajustes…" />
    } @else {
      @if (saveError(); as error) {
        <app-alert tone="danger" class="mb-3 block">{{ error.message }}</app-alert>
      }
      @if (message(); as message) {
        <app-alert tone="success" class="mb-3 block">{{ message }}</app-alert>
      }
      @if (settings().length === 0) {
        <app-empty title="No hay ajustes disponibles" />
      } @else {
        <div class="space-y-3">
          @for (setting of settings(); track setting.key) {
            <app-agent-setting-form
              [setting]="setting"
              [busy]="saving() !== null"
              (save)="save($event.key, $event.value)"
            />
          }
        </div>
      }
    }
  `,
})
export class AgentSettingsPage implements OnInit {
  private readonly api = inject(AgentService);
  private loadSub?: Subscription;
  private saveSub?: Subscription;
  protected readonly settings = signal<AgentSetting[]>([]);
  protected readonly loading = signal(false);
  protected readonly error = signal<AppError | null>(null);
  protected readonly saveError = signal<AppError | null>(null);
  protected readonly saving = signal<string | null>(null);
  protected readonly message = signal<string | null>(null);

  constructor() {
    inject(DestroyRef).onDestroy(() => {
      this.loadSub?.unsubscribe();
      this.saveSub?.unsubscribe();
    });
  }

  ngOnInit(): void {
    this.load();
  }

  protected load(): void {
    this.loadSub?.unsubscribe();
    this.loading.set(true);
    this.error.set(null);
    this.loadSub = this.api.settings().subscribe({
      next: (settings) => {
        this.settings.set(settings);
        this.loading.set(false);
      },
      error: (error: unknown) => {
        this.error.set(toAppError(error));
        this.loading.set(false);
      },
    });
  }

  protected save(key: string, value: string): void {
    if (this.saving() !== null || this.loading()) return;
    this.saving.set(key);
    this.saveError.set(null);
    this.message.set(null);
    this.saveSub = this.api.updateSetting(key, value).subscribe({
      next: (setting) => {
        this.settings.update((items) => items.map((item) => (item.key === key ? setting : item)));
        this.saving.set(null);
        this.message.set(`Se guardó ${key}.`);
      },
      error: (error: unknown) => {
        this.saving.set(null);
        this.saveError.set(toAppError(error));
      },
    });
  }
}
