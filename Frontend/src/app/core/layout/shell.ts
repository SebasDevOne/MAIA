import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { SessionService } from '@core/auth/session.service';
import { Badge } from '@shared/ui/badge';
import { Icon } from '@shared/ui/icon';
import { filter } from 'rxjs';
import { navItemsFor } from './nav-items';
import { ThemeService } from './theme.service';

/**
 * Marco de las pantallas con sesión: barra superior, menú lateral filtrado por rol y contenido.
 * En pantallas angostas el menú se abre como panel.
 */
@Component({
  selector: 'app-shell',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, Icon, Badge],
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { '(document:keydown.escape)': 'closeMenus()' },
  template: `
    <a href="#contenido" class="sr-only-focusable btn btn-primary fixed top-2 left-2 z-50">
      Saltar al contenido
    </a>
    <header
      class="border-line bg-surface sticky top-0 z-30 flex h-14 items-center gap-2 border-b px-4"
    >
      <button
        type="button"
        class="btn btn-ghost md:hidden"
        [attr.aria-expanded]="menuOpen()"
        aria-controls="menu-principal"
        aria-label="Abrir menú"
        (click)="menuOpen.set(!menuOpen())"
      >
        <app-icon name="menu" [size]="18" />
      </button>
      <a [routerLink]="home()" class="flex items-baseline gap-2">
        <span class="text-primary font-semibold">MAIA</span>
        <span class="text-muted hidden text-xs sm:inline">Mesa de ayuda</span>
      </a>
      <div class="ml-auto flex items-center gap-1">
        <a
          routerLink="/notificaciones"
          class="btn btn-ghost"
          aria-label="Notificaciones"
          title="Notificaciones"
        >
          <app-icon name="bell" [size]="18" />
          <!-- Contador de no leídas: lo agrega el módulo de notificaciones. -->
        </a>
        <button
          type="button"
          class="btn btn-ghost"
          (click)="theme.toggle()"
          [attr.aria-label]="theme.theme() === 'dark' ? 'Usar tema claro' : 'Usar tema oscuro'"
          [title]="theme.theme() === 'dark' ? 'Tema claro' : 'Tema oscuro'"
        >
          <app-icon [name]="theme.theme() === 'dark' ? 'sun' : 'moon'" [size]="18" />
        </button>
        <div class="relative">
          <button
            type="button"
            class="btn btn-ghost"
            [attr.aria-expanded]="userOpen()"
            aria-controls="menu-usuario"
            (click)="userOpen.set(!userOpen())"
          >
            <app-icon name="user" [size]="18" />
            <span class="hidden max-w-40 truncate sm:inline">{{ profile()?.fullName }}</span>
            <app-icon name="chevron-down" [size]="14" />
          </button>
          @if (userOpen()) {
            <div id="menu-usuario" class="panel absolute right-0 mt-1 w-64 p-3 shadow-lg">
              <p class="truncate text-sm font-medium">{{ profile()?.fullName }}</p>
              <p class="text-muted truncate text-xs">{{ profile()?.email }}</p>
              <div class="mt-2 flex flex-wrap items-center gap-2">
                <app-badge kind="role" [value]="profile()?.role" />
                @if (profile()?.customerName; as customer) {
                  <span class="text-muted text-xs">{{ customer }}</span>
                }
              </div>
              <hr class="border-line my-3" />
              <button
                type="button"
                class="btn btn-ghost w-full justify-start"
                [disabled]="leaving()"
                (click)="logout()"
              >
                <app-icon name="logout" /> Cerrar sesión
              </button>
              <button
                type="button"
                class="btn btn-ghost w-full justify-start"
                [disabled]="leaving()"
                (click)="logoutAll()"
              >
                <app-icon name="lock" /> Cerrar sesión en todos los dispositivos
              </button>
            </div>
          }
        </div>
      </div>
    </header>

    <div class="md:flex">
      <nav
        id="menu-principal"
        aria-label="Menú principal"
        class="border-line bg-surface md:sticky md:top-14 md:block md:h-[calc(100dvh-3.5rem)] md:w-56 md:shrink-0 md:border-r"
        [class.hidden]="!menuOpen()"
      >
        <ul class="space-y-0.5 p-2">
          @for (item of items(); track item.path) {
            <li>
              <a
                [routerLink]="item.path"
                routerLinkActive="bg-surface-alt text-primary font-semibold"
                [routerLinkActiveOptions]="{ exact: !!item.exact }"
                ariaCurrentWhenActive="page"
                class="hover:bg-surface-alt flex items-center gap-2 rounded-md px-3 py-2 text-sm"
              >
                <app-icon [name]="item.icon" />
                {{ item.label }}
              </a>
            </li>
          }
        </ul>
      </nav>
      <main id="contenido" tabindex="-1" class="min-w-0 flex-1 px-4 py-5 md:px-6">
        <div class="mx-auto max-w-6xl">
          <router-outlet />
        </div>
      </main>
    </div>
  `,
})
export class Shell {
  private readonly session = inject(SessionService);
  protected readonly theme = inject(ThemeService);

  protected readonly profile = this.session.profile;
  protected readonly items = computed(() => navItemsFor(this.session.role()));
  protected readonly home = computed(() => this.session.homePath());
  protected readonly menuOpen = signal(false);
  protected readonly userOpen = signal(false);
  protected readonly leaving = signal(false);

  constructor() {
    inject(Router)
      .events.pipe(
        filter((e) => e instanceof NavigationEnd),
        takeUntilDestroyed(),
      )
      .subscribe(() => this.closeMenus());
  }

  protected closeMenus(): void {
    this.menuOpen.set(false);
    this.userOpen.set(false);
  }

  protected async logout(): Promise<void> {
    this.leaving.set(true);
    await this.session.logout();
  }

  protected async logoutAll(): Promise<void> {
    this.leaving.set(true);
    try {
      await this.session.logoutAll();
    } finally {
      this.leaving.set(false);
    }
  }
}
