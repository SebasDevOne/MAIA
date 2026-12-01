import { ChangeDetectionStrategy, Component, input } from '@angular/core';

let nextId = 0;

/**
 * Marca de MAIA: un monitor con la chispa del agente de IA en la pantalla, rodeado de los equipos
 * que atiende la mesa de ayuda (servidor, contenedores y portátil) y unas pistas de circuito.
 * La fuente está en `docs/marca/logo.svg`; `docs/marca/logo-16.svg` es la versión simple para
 * el favicon de 16 px, donde tanto detalle no se distingue.
 * Cada instancia usa su propio id de degradado: si una copia queda oculta con `display: none`,
 * las demás no pierden el color.
 */
@Component({
  selector: 'app-logo',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { class: 'inline-flex shrink-0', 'aria-hidden': 'true' },
  template: `
    <svg
      viewBox="0 0 48 48"
      [attr.width]="size()"
      [attr.height]="size()"
      class="drop-shadow-sm transition-transform duration-300 ease-out"
    >
      <defs>
        <linearGradient [attr.id]="gradientId" x1="0" y1="0" x2="1" y2="1">
          <stop offset="0" stop-color="#14a088" />
          <stop offset="1" stop-color="#0a4f45" />
        </linearGradient>
      </defs>
      <rect width="48" height="48" rx="12" [attr.fill]="'url(#' + gradientId + ')'" />
      <rect
        x="0.5"
        y="0.5"
        width="47"
        height="47"
        rx="11.5"
        fill="none"
        stroke="#fff"
        stroke-opacity="0.14"
      />
      <g fill="none" stroke="#fff" stroke-opacity=".16" stroke-width="1" stroke-linecap="round">
        <path d="M5 9h7l3 3M5 16h4M27 4v4l2 2" />
      </g>
      <g fill="#fff" fill-opacity=".22">
        <circle cx="15.5" cy="12.5" r="1" />
        <circle cx="9.5" cy="16" r="1" />
        <circle cx="29.5" cy="10.5" r="1" />
      </g>
      <rect x="31" y="6" width="12.5" height="27" rx="2.5" fill="#cfeee7" />
      <path d="M31 15h12.5M31 24h12.5" stroke="#0e7a68" stroke-width="1.4" />
      <path
        d="M33.5 10.5h4M33.5 19.5h4M33.5 28.5h4"
        stroke="#0e7a68"
        stroke-width="1.3"
        stroke-linecap="round"
        stroke-opacity=".55"
      />
      <circle cx="40.3" cy="10.5" r="1.2" fill="#0d6e5f" />
      <circle cx="40.3" cy="19.5" r="1.2" fill="#0d6e5f" />
      <circle class="logo-dot" cx="40.3" cy="28.5" r="1.2" fill="#14c59f" />
      <g stroke="#0b5a4e" stroke-width="1.4">
        <rect x="3.5" y="33" width="11" height="7" rx="1.2" fill="#9fe3d4" />
        <rect x="6.5" y="26" width="11" height="7" rx="1.2" fill="#7fd8c4" />
      </g>
      <path
        d="M6.5 35v3M9 35v3M11.5 35v3M9.5 28v3M12 28v3M14.5 28v3"
        stroke="#0b5a4e"
        stroke-width="1"
        stroke-opacity=".6"
        stroke-linecap="round"
      />
      <rect
        x="11"
        y="12.5"
        width="22.5"
        height="16.5"
        rx="2.8"
        fill="#fff"
        stroke="#0b5a4e"
        stroke-width="2"
      />
      <rect x="13.7" y="15.2" width="17.1" height="11.1" rx="1.4" fill="#0d6e5f" />
      <path
        class="logo-spark"
        d="M22.25 16.4c.45 2.6 1.4 3.6 4 4.1-2.6.45-3.55 1.45-4 4.1-.45-2.65-1.4-3.65-4-4.1 2.6-.5 3.55-1.5 4-4.1z"
        fill="#7ff0d8"
      />
      <path d="M20.6 30h3.3v2.3h-3.3z" fill="#fff" />
      <rect x="16.8" y="32.2" width="10.9" height="2.4" rx="1.2" fill="#fff" />
      <rect
        x="29.5"
        y="34"
        width="12"
        height="7.5"
        rx="1.3"
        fill="#fff"
        stroke="#0b5a4e"
        stroke-width="1.6"
      />
      <rect x="31.3" y="35.7" width="8.4" height="4.1" rx=".6" fill="#14a088" />
      <path
        d="M27.3 41.2h16.4l-1.4 2.3H28.7z"
        fill="#cfeee7"
        stroke="#0b5a4e"
        stroke-width="1.2"
        stroke-linejoin="round"
      />
    </svg>
  `,
  styles: `
    .logo-spark {
      transform-box: fill-box;
      transform-origin: center;
      animation: logo-spark 3.2s ease-in-out infinite;
    }
    .logo-dot {
      animation: logo-dot 3.2s ease-in-out infinite;
    }
    :host(:hover) svg {
      transform: rotate(-6deg) scale(1.05);
    }
    @keyframes logo-spark {
      0%,
      70%,
      100% {
        transform: scale(1) rotate(0);
      }
      82% {
        transform: scale(1.18) rotate(45deg);
      }
    }
    @keyframes logo-dot {
      0%,
      70%,
      100% {
        opacity: 1;
      }
      76%,
      88% {
        opacity: 0.25;
      }
      82% {
        opacity: 1;
      }
    }
    @media (prefers-reduced-motion: reduce) {
      .logo-spark,
      .logo-dot {
        animation: none;
      }
      :host(:hover) svg {
        transform: none;
      }
    }
  `,
})
export class Logo {
  readonly size = input(32);
  protected readonly gradientId = `maia-logo-${nextId++}`;
}
