import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { SessionService } from '@core/auth/session.service';
import { NotificationService } from '@core/notifications/notification.service';
import { Badge } from '@shared/ui/badge';
import { Icon } from '@shared/ui/icon';
import { Logo } from '@shared/ui/logo';
import { filter } from 'rxjs';
import { navItemsFor } from './nav-items';
import { ThemeService } from './theme.service';

/**
 * Marco de las pantallas con sesión: barra superior, menú lateral filtrado por rol y contenido.
 * En pantallas angostas el menú se abre como panel deslizable sobre el contenido.
 */
@Component({
  selector: 'app-shell',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, Icon, Badge, Logo],
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: {
    '(document:keydown.escape)': 'closeMenus()',
    '(document:click)': 'onDocumentClick($event)',
  },
  template: `
    <a href="#contenido" class="sr-only-focusable btn btn-primary fixed top-2 left-2 z-50">
      Saltar al contenido
    </a>
    <header
      class="border-line bg-surface/90 sticky top-0 z-30 flex h-14 items-center gap-2 border-b px-3 backdrop-blur sm:px-4"
    >
      <button
        type="button"
        class="btn btn-ghost px-2 md:hidden"
        [attr.aria-expanded]="menuOpen()"
        aria-controls="menu-principal"
        aria-label="Abrir menú"
        (click)="menuOpen.set(!menuOpen())"
      >
        <app-icon [name]="menuOpen() ? 'x' : 'menu'" [size]="18" />
      </button>
      <a
        [routerLink]="home()"
        class="flex items-center gap-2.5 rounded-md"
        aria-label="MAIA, ir al inicio"
      >
        <app-logo [size]="32" />
        <span class="leading-tight">
          <span class="block text-sm font-semibold">MAIA</span>
          <span class="text-muted hidden text-[11px] sm:block">Mesa de ayuda inteligente</span>
        </span>
      </a>

      <div class="ml-auto flex items-center gap-1">
        <a
          routerLink="/notificaciones"
          routerLinkActive="text-primary"
          class="btn btn-ghost relative px-2"
          [attr.aria-label]="notificationLabel()"
          [attr.title]="notificationLabel()"
        >
          <app-icon name="bell" [size]="18" />
          @if (notifications.unreadCount(); as count) {
            <span
              class="bg-danger text-on-primary absolute -top-1 -right-1 rounded-full px-1 text-[10px] font-semibold"
              aria-hidden="true"
            >
              {{ count > 99 ? '99+' : count }}
            </span>
          }
          @if (notifications.countError()) {
            <span
              class="text-danger absolute -bottom-1 -right-1 text-xs font-bold"
              aria-hidden="true"
              >!</span
            >
          }
        </a>
        <button
          type="button"
          class="btn btn-ghost px-2"
          (click)="theme.toggle()"
          [attr.aria-label]="theme.theme() === 'dark' ? 'Usar tema claro' : 'Usar tema oscuro'"
          [title]="theme.theme() === 'dark' ? 'Tema claro' : 'Tema oscuro'"
        >
          <app-icon [name]="theme.theme() === 'dark' ? 'sun' : 'moon'" [size]="18" />
        </button>
        <div class="relative" data-user-menu>
          <button
            type="button"
            class="btn btn-ghost gap-2 px-1.5 sm:px-2"
            [attr.aria-expanded]="userOpen()"
            aria-controls="menu-usuario"
            aria-label="Menú de usuario"
            (click)="userOpen.set(!userOpen())"
          >
            <span
              class="bg-primary-soft text-primary inline-flex size-7 items-center justify-center rounded-full text-xs font-semibold"
              aria-hidden="true"
              >{{ initials() }}</span
            >
            <span class="hidden max-w-40 truncate text-sm sm:block">{{ firstName() }}</span>
            <app-icon
              name="chevron-down"
              [size]="14"
              class="text-muted transition-transform duration-200"
              [class.rotate-180]="userOpen()"
            />
          </button>
          @if (userOpen()) {
            <div
              id="menu-usuario"
              class="panel animate-pop-in absolute right-0 mt-2 w-72 origin-top-right p-1.5 shadow-lg"
            >
              <div class="flex items-center gap-3 px-2.5 py-2.5">
                <span
                  class="bg-primary text-on-primary inline-flex size-10 shrink-0 items-center justify-center rounded-full text-sm font-semibold"
                  aria-hidden="true"
                  >{{ initials() }}</span
                >
                <div class="min-w-0">
                  <p class="truncate text-sm font-semibold">{{ profile()?.fullName }}</p>
                  <p class="text-muted truncate text-xs">{{ profile()?.email }}</p>
                </div>
              </div>
              <div class="flex flex-wrap items-center gap-2 px-2.5 pb-2.5">
                <app-badge kind="role" [value]="profile()?.role" />
                @if (profile()?.customerName; as customer) {
                  <span class="text-muted truncate text-xs">{{ customer }}</span>
                }
              </div>
              <hr class="border-line" />
              <div class="pt-1.5">
                <button
                  type="button"
                  class="btn btn-ghost w-full justify-start font-normal"
                  [disabled]="leaving()"
                  (click)="logout()"
                >
                  <app-icon name="logout" /> Cerrar sesión
                </button>
                <button
                  type="button"
                  class="btn btn-ghost w-full justify-start font-normal"
                  [disabled]="leaving()"
                  (click)="logoutAll()"
                >
                  <app-icon name="lock" /> Cerrar sesión en todos los dispositivos
                </button>
              </div>
            </div>
          }
        </div>
      </div>
    </header>

    <div class="md:flex">
      @if (menuOpen()) {
        <button
          type="button"
          class="animate-fade-in fixed inset-0 top-14 z-20 bg-black/30 md:hidden"
          aria-label="Cerrar menú"
          (click)="menuOpen.set(false)"
        ></button>
      }
      <nav
        id="menu-principal"
        aria-label="Menú principal"
        class="border-line bg-surface fixed top-14 bottom-0 left-0 z-20 w-64 border-r transition-transform duration-300 ease-out md:sticky md:h-[calc(100dvh-3.5rem)] md:w-60 md:shrink-0 md:translate-x-0"
        [class.-translate-x-full]="!menuOpen()"
        [attr.inert]="menuOpen() || isDesktop() ? null : ''"
      >
        <p class="text-muted px-5 pt-5 pb-2 text-[11px] font-semibold tracking-wider uppercase">
          Menú
        </p>
        <ul class="space-y-0.5 px-3">
          @for (item of items(); track item.path) {
            <li>
              <a
                [routerLink]="item.path"
                routerLinkActive="nav-active"
                [routerLinkActiveOptions]="{ exact: !!item.exact }"
                ariaCurrentWhenActive="page"
                class="group text-muted hover:bg-surface-alt hover:text-text relative flex items-center gap-2.5 rounded-md px-3 py-2 text-sm transition-colors"
              >
                <app-icon
                  [name]="item.icon"
                  class="transition-transform duration-200 group-hover:scale-110"
                />
                {{ item.label }}
              </a>
            </li>
          }
        </ul>
      </nav>
      <main id="contenido" tabindex="-1" class="min-w-0 flex-1 px-4 py-6 outline-none md:px-8">
        <div class="mx-auto max-w-6xl">
          <router-outlet />
        </div>
      </main>
    </div>
  `,
  styles: `
    .nav-active {
      background: var(--c-primary-soft);
      color: var(--c-primary);
      font-weight: 600;
    }
    .nav-active::before {
      content: '';
      position: absolute;
      left: -0.75rem;
      top: 0.4rem;
      bottom: 0.4rem;
      width: 3px;
      border-radius: 0 3px 3px 0;
      background: var(--c-primary);
    }
  `,
})
export class Shell {
  private readonly session = inject(SessionService);
  protected readonly notifications = inject(NotificationService);
  protected readonly theme = inject(ThemeService);

  protected readonly notificationLabel = computed(() => {
    const count = this.notifications.unreadCount();
    if (this.notifications.countError()) {
      return count === null
        ? 'Notificaciones: no se pudo actualizar el contador'
        : `Notificaciones: ${count} no leídas; no se pudo actualizar el contador`;
    }
    return count === null
      ? 'Notificaciones: contador no disponible'
      : `Notificaciones: ${count} no leídas`;
  });
  protected readonly profile = this.session.profile;
  protected readonly items = computed(() => navItemsFor(this.session.role()));
  protected readonly home = computed(() => this.session.homePath());
  protected readonly initials = computed(() => {
    const parts = (this.profile()?.fullName ?? '').trim().split(/\s+/).filter(Boolean);
    return ((parts[0]?.[0] ?? '') + (parts[1]?.[0] ?? '')).toUpperCase() || '?';
  });
  protected readonly firstName = computed(
    () => (this.profile()?.fullName ?? '').trim().split(/\s+/)[0] ?? '',
  );
  protected readonly menuOpen = signal(false);
  protected readonly userOpen = signal(false);
  protected readonly leaving = signal(false);

  private readonly desktopQuery = globalThis.matchMedia?.('(min-width: 768px)');
  protected readonly isDesktop = signal(this.desktopQuery?.matches ?? true);

  constructor() {
    inject(Router)
      .events.pipe(
        filter((e) => e instanceof NavigationEnd),
        takeUntilDestroyed(),
      )
      .subscribe(() => this.closeMenus());
    this.desktopQuery?.addEventListener?.('change', (e) => this.isDesktop.set(e.matches));
  }

  protected closeMenus(): void {
    this.menuOpen.set(false);
    this.userOpen.set(false);
  }

  /** Cierra el menú de usuario al hacer clic fuera de él. */
  protected onDocumentClick(event: Event): void {
    if (!this.userOpen()) return;
    const target = event.target;
    if (target instanceof Element && target.closest('[data-user-menu]')) return;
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
