import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  effect,
  input,
  output,
  viewChild,
} from '@angular/core';

/**
 * Diálogo de confirmación sobre `<dialog>` nativo (foco atrapado y Escape gratis).
 * Uso: `<app-confirm-dialog [open]="x()" title="Desactivar" (confirmed)="..." (closed)="x.set(false)">`.
 */
@Component({
  selector: 'app-confirm-dialog',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <dialog
      #dialog
      class="bg-surface text-text border-line m-auto w-[min(28rem,calc(100vw-2rem))] rounded-lg border p-0 backdrop:bg-black/40"
      [attr.aria-labelledby]="'confirm-title'"
      (close)="closed.emit()"
    >
      <div class="space-y-3 p-4">
        <h2 id="confirm-title">{{ title() }}</h2>
        <div class="text-muted text-sm"><ng-content /></div>
        <div class="flex justify-end gap-2 pt-2">
          <button type="button" class="btn btn-secondary" (click)="dialog.close()">Cancelar</button>
          <button
            type="button"
            class="btn"
            [class.btn-danger]="danger()"
            [class.btn-primary]="!danger()"
            [disabled]="busy()"
            (click)="confirmed.emit()"
          >
            {{ confirmLabel() }}
          </button>
        </div>
      </div>
    </dialog>
  `,
})
export class ConfirmDialog {
  readonly open = input(false);
  readonly title = input('Confirmar');
  readonly confirmLabel = input('Confirmar');
  readonly danger = input(false);
  readonly busy = input(false);
  readonly confirmed = output();
  readonly closed = output();

  private readonly dialog = viewChild.required<ElementRef<HTMLDialogElement>>('dialog');

  constructor() {
    effect(() => {
      const el = this.dialog().nativeElement;
      if (this.open() && !el.open) el.showModal?.();
      if (!this.open() && el.open) el.close();
    });
  }
}
