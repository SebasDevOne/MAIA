import { Provider } from '@angular/core';
import { APP_CONFIG, AppConfig, DEFAULT_APP_CONFIG } from '@shared/util/app-config';

/**
 * Único punto donde se fija la configuración de la aplicación. El token vive en shared/util para que
 * shared/data-access también lo pueda leer sin depender de core.
 */
export function provideAppConfig(overrides: Partial<AppConfig> = {}): Provider {
  return { provide: APP_CONFIG, useValue: { ...DEFAULT_APP_CONFIG, ...overrides } };
}
