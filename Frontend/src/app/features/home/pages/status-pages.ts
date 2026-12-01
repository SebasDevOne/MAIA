import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { SessionService } from '@core/auth/session.service';
import { Empty } from '@shared/ui/view-state';

/** 403: el rol no permite entrar a esa pantalla. */
@Component({
  selector: 'app-forbidden-page',
  imports: [Empty, RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-empty
      icon="lock"
      title="No tienes permiso para ver esta página"
      hint="Tu rol no tiene acceso a esta sección. Si crees que es un error, habla con un administrador."
    >
      <a [routerLink]="home()" class="btn btn-primary mt-2">Ir al inicio</a>
    </app-empty>
  `,
})
export class ForbiddenPage {
  private readonly session = inject(SessionService);
  protected readonly home = computed(() => this.session.homePath());
}

/** 404 dentro de la aplicación. */
@Component({
  selector: 'app-not-found-page',
  imports: [Empty, RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-empty icon="search" title="Página no encontrada" hint="La dirección no existe o cambió.">
      <a [routerLink]="home()" class="btn btn-primary mt-2">Ir al inicio</a>
    </app-empty>
  `,
})
export class NotFoundPage {
  private readonly session = inject(SessionService);
  protected readonly home = computed(() => this.session.homePath());
}
