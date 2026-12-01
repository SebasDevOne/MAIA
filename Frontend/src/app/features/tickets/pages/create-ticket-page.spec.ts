import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { CreateTicketPage } from './create-ticket-page';

const settle = () => new Promise<void>((r) => setTimeout(r, 0));

describe('CreateTicketPage', () => {
  let ctrl: HttpTestingController;
  let router: Router;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [CreateTicketPage],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    ctrl = TestBed.inject(HttpTestingController);
    router = TestBed.inject(Router);
    vi.spyOn(router, 'navigate').mockResolvedValue(true);
  });

  afterEach(() => ctrl.verify());

  function render() {
    const fixture = TestBed.createComponent(CreateTicketPage);
    fixture.detectChanges();
    const el = fixture.nativeElement as HTMLElement;
    const type = (id: string, value: string) => {
      const input = el.querySelector<HTMLInputElement | HTMLTextAreaElement>(`#${id}`)!;
      input.value = value;
      input.dispatchEvent(new Event('input'));
    };
    const submit = () => el.querySelector('form')!.dispatchEvent(new Event('submit'));
    return { fixture, el, type, submit };
  }

  it('no envía si es inválido y muestra los errores', async () => {
    const { fixture, el, type, submit } = render();
    type('title', 'abc');
    submit();
    await fixture.whenStable();
    fixture.detectChanges();
    ctrl.expectNone('/api/tickets');
    expect(el.textContent).toContain('al menos 5');
    expect(el.textContent).toContain('La descripción es obligatoria');
  });

  it('envía los valores recortados y abre el detalle', async () => {
    const { type, submit } = render();
    type('title', '   Sin wifi en la sala   ');
    type('description', '  No hay red desde esta mañana  ');
    submit();
    const req = ctrl.expectOne('/api/tickets');
    expect(req.request.body).toEqual({
      title: 'Sin wifi en la sala',
      description: 'No hay red desde esta mañana',
    });
    req.flush({ id: 41, code: 'TCK-000041', status: 'NEW', title: 'x', description: 'y' });
    await settle();
    expect(router.navigate).toHaveBeenCalledWith(['/tickets', 41], {
      queryParams: { creado: 1 },
    });
  });

  it('pone el error 400 del servidor junto al campo', async () => {
    const { fixture, el, type, submit } = render();
    type('title', 'Titulo valido');
    type('description', 'Descripcion valida y larga');
    submit();
    ctrl
      .expectOne('/api/tickets')
      .flush(
        {
          status: 400,
          detail: 'Hay campos con datos invalidos',
          errors: { title: ['Titulo repetido'] },
        },
        { status: 400, statusText: 'Bad Request' },
      );
    await settle();
    fixture.detectChanges();
    expect(el.querySelector('#title-error')?.textContent).toContain('Titulo repetido');
    expect(el.querySelector('#title')?.getAttribute('aria-invalid')).toBe('true');
  });
});
