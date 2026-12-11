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
import { codePointLength, numberRule, textRule } from '@shared/forms/validators';
import { ConfirmDialog } from '@shared/ui/confirm-dialog';
import { Icon } from '@shared/ui/icon';
import { PageHeader } from '@shared/ui/page-header';
import { Alert, Empty, ErrorState, Loading } from '@shared/ui/view-state';
import { DateTimePipe } from '@shared/util/date-time';
import { AdminList } from '../data-access/admin-list';
import { AdministrationApi } from '../data-access/administration.api';
import {
  focusOpenForm,
  showFormError,
  toNumber,
} from '../forms/admin-validators';
import { Article, ArticleRequest } from '../models/admin.models';

/** Artículos de la base de conocimiento con los que el agente sugiere soluciones. */
@Component({
  selector: 'app-articles-page',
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
    DateTimePipe,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-page-header
      title="Artículos"
      subtitle="Base de conocimiento: el agente sugiere estos artículos al atender tickets."
    >
      @if (editing() === null) {
        <button type="button" class="btn btn-primary" (click)="openNew()">
          <app-icon name="plus" [size]="14" /> Nuevo artículo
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
        aria-labelledby="article-form-title"
      >
        <h2 id="article-form-title">
          {{ editing() === 'new' ? 'Nuevo artículo' : 'Editar artículo' }}
        </h2>
        @if (formError(); as message) {
          <app-alert tone="danger">{{ message }}</app-alert>
        }
        <div class="grid gap-4 sm:grid-cols-[1fr_2fr]">
          <div>
            <label class="field-label" for="article-category">Categoría</label>
            <select
              id="article-category"
              class="input"
              formControlName="categoryId"
              [attr.aria-invalid]="invalid(form.controls.categoryId)"
              aria-describedby="article-category-error"
            >
              <option [ngValue]="null">Selecciona una categoría</option>
              @for (category of categories.items(); track category.id) {
                <option [ngValue]="category.id">{{ category.name }}</option>
              }
            </select>
            <app-field-error id="article-category-error" [control]="form.controls.categoryId" />
          </div>
          <div>
            <label class="field-label" for="article-title">Título</label>
            <input
              id="article-title"
              class="input"
              formControlName="title"
              maxlength="150"
              autocomplete="off"
              [attr.aria-invalid]="invalid(form.controls.title)"
              aria-describedby="article-title-error"
            />
            <app-field-error id="article-title-error" [control]="form.controls.title" />
          </div>
        </div>
        <div>
          <label class="field-label" for="article-content">Contenido</label>
          <textarea
            id="article-content"
            class="input min-h-48"
            formControlName="content"
            [attr.aria-invalid]="invalid(form.controls.content)"
            aria-describedby="article-content-count article-content-error"
          ></textarea>
          <p id="article-content-count" class="text-muted mt-1 text-xs">
            {{ contentLength() }} de 20000 caracteres (mínimo 10).
          </p>
          <app-field-error id="article-content-error" [control]="form.controls.content" />
        </div>
        <div class="flex justify-end gap-2">
          <button type="button" class="btn btn-secondary" (click)="close()">Cancelar</button>
          <button type="submit" class="btn btn-primary" [disabled]="list.busy()">
            {{ list.busy() ? 'Guardando…' : 'Guardar' }}
          </button>
        </div>
      </form>
    }

    <div class="mb-3 flex flex-wrap items-end gap-3">
      <div>
        <label class="field-label" for="article-filter">Filtrar por categoría</label>
        <select
          #filter
          id="article-filter"
          class="input"
          [value]="filterValue()"
          (change)="filterBy(filter.value)"
        >
          <option value="">Todas</option>
          @for (category of categories.items(); track category.id) {
            <option [value]="category.id">{{ category.name }}</option>
          }
        </select>
      </div>
    </div>

    @if (list.error(); as error) {
      <app-error-state [message]="error.message" (retry)="list.load()" />
    } @else if (list.loading() && !list.loaded()) {
      <app-loading variant="table" label="Cargando artículos…" />
    } @else if (list.items().length === 0) {
      <app-empty
        title="No hay artículos activos"
        [hint]="categoryFilter() === null ? null : 'Prueba con otra categoría.'"
      />
    } @else {
      <div class="panel overflow-x-auto" [attr.aria-busy]="list.loading()">
        <table class="data-table">
          <caption class="sr-only">
            Artículos activos
          </caption>
          <thead>
            <tr>
              <th scope="col">Título</th>
              <th scope="col">Categoría</th>
              <th scope="col">Creado</th>
              <th scope="col"><span class="sr-only">Acciones</span></th>
            </tr>
          </thead>
          <tbody>
            @for (article of list.items(); track article.id) {
              <tr>
                <td class="font-medium">{{ article.title }}</td>
                <td>{{ article.categoryName }}</td>
                <td>{{ article.createdAt | dateTime }}</td>
                <td class="text-right whitespace-nowrap">
                  <button
                    type="button"
                    class="btn btn-ghost"
                    [attr.aria-label]="'Editar ' + article.title"
                    (click)="openEdit(article)"
                  >
                    Editar
                  </button>
                  <button
                    type="button"
                    class="btn btn-ghost text-danger"
                    [attr.aria-label]="'Desactivar ' + article.title"
                    (click)="toDeactivate.set(article)"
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
      title="Desactivar artículo"
      confirmLabel="Desactivar"
      [danger]="true"
      [busy]="list.busy()"
      (confirmed)="deactivate()"
      (closed)="toDeactivate.set(null)"
    >
      ¿Desactivar <strong>{{ toDeactivate()?.title }}</strong>? El agente dejará de sugerirlo.
      Lo puedes reactivar en Inactivos.
    </app-confirm-dialog>
  `,
})
export class ArticlesPage implements OnInit {
  private readonly api = inject(AdministrationApi);
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef);
  private readonly injector = inject(Injector);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly categoryFilter = signal<number | null>(null);
  protected readonly list = new AdminList(
    () => this.api.articles(this.categoryFilter()),
    this.destroyRef,
  );
  protected readonly categories = new AdminList(() => this.api.categories(), this.destroyRef);
  protected readonly invalid = isInvalid;
  protected readonly editing = signal<Article | 'new' | null>(null);
  protected readonly formError = signal<string | null>(null);
  protected readonly toDeactivate = signal<Article | null>(null);

  protected readonly form = new FormGroup({
    categoryId: new FormControl<number | null>(null, {
      validators: numberRule('La categoría', { required: true, integer: true, min: 1 }),
    }),
    title: new FormControl('', {
      nonNullable: true,
      validators: textRule('El título', { required: true, max: 150, noNull: true }),
    }),
    content: new FormControl('', {
      nonNullable: true,
      validators: textRule('El contenido', { required: true, min: 10, max: 20000, noNull: true }),
    }),
  });

  ngOnInit(): void {
    this.list.load();
    this.categories.load();
  }

  protected filterValue(): string {
    const id = this.categoryFilter();
    return id === null ? '' : String(id);
  }

  protected filterBy(value: string): void {
    this.categoryFilter.set(value ? Number(value) : null);
    this.list.load();
  }

  protected contentLength(): number {
    return codePointLength(this.form.controls.content.value.trim());
  }

  protected openNew(): void {
    this.form.reset({ categoryId: this.categoryFilter(), title: '', content: '' });
    this.open('new');
  }

  protected openEdit(article: Article): void {
    this.form.reset({
      categoryId: article.categoryId,
      title: article.title,
      content: article.content,
    });
    this.open(article);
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
    const body: ArticleRequest = {
      categoryId: toNumber(value.categoryId),
      title: value.title.trim(),
      content: value.content.trim(),
    };
    this.formError.set(null);
    this.list.run(
      editing === 'new' ? this.api.createArticle(body) : this.api.updateArticle(editing.id, body),
      {
        success: editing === 'new' ? `Se creó el artículo «${body.title}».` : 'Se guardó el artículo.',
        done: () => this.close(),
        failed: (error) => showFormError(this.form, error, this.formError),
      },
    );
  }

  protected deactivate(): void {
    const article = this.toDeactivate();
    if (!article) return;
    this.list.run(this.api.deactivateArticle(article.id), {
      success: `Se desactivó «${article.title}».`,
    });
    this.toDeactivate.set(null);
  }

  private open(target: Article | 'new'): void {
    this.list.clearNotice();
    this.formError.set(null);
    this.editing.set(target);
    focusOpenForm(this.host.nativeElement, this.injector);
  }
}
