import { ChangeDetectionStrategy, Component } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { Icon, IconName } from '@shared/ui/icon';

interface Section {
  label: string;
  path: string;
  icon: IconName;
}

/** Marco de Administración: pestañas de secciones y la página activa debajo. */
@Component({
  selector: 'app-administration-shell',
  imports: [RouterLink, RouterLinkActive, RouterOutlet, Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <nav aria-label="Secciones de administración" class="border-line mb-5 overflow-x-auto border-b">
      <ul class="flex min-w-max gap-1">
        @for (section of sections; track section.path) {
          <li>
            <a
              [routerLink]="section.path"
              routerLinkActive="border-primary text-primary"
              #rla="routerLinkActive"
              [attr.aria-current]="rla.isActive ? 'page' : null"
              class="text-muted hover:text-text -mb-px inline-flex items-center gap-1.5 border-b-2 border-transparent px-3 py-2 text-sm font-medium"
            >
              <app-icon [name]="section.icon" [size]="14" />
              {{ section.label }}
            </a>
          </li>
        }
      </ul>
    </nav>
    <router-outlet />
  `,
})
export class AdministrationShell {
  protected readonly sections: readonly Section[] = [
    { label: 'Categorías', path: 'categorias', icon: 'list' },
    { label: 'Tipos de cliente', path: 'tipos-de-cliente', icon: 'sort' },
    { label: 'Clientes', path: 'clientes', icon: 'users' },
    { label: 'Técnicos', path: 'tecnicos', icon: 'wrench' },
    { label: 'Reglas SLA', path: 'reglas-sla', icon: 'clock' },
    { label: 'Artículos', path: 'articulos', icon: 'help' },
    { label: 'Usuarios y roles', path: 'usuarios', icon: 'shield' },
    { label: 'Inactivos', path: 'inactivos', icon: 'refresh' },
  ];
}
