import { TestBed } from '@angular/core/testing';
import { SettingForm } from './setting-form';

describe('SettingForm', () => {
  function render(key: string, value: string) {
    const fixture = TestBed.createComponent(SettingForm);
    fixture.componentRef.setInput('setting', { key, value, description: null, updatedAt: null });
    const emitted: { key: string; value: string }[] = [];
    fixture.componentInstance.save.subscribe((entry) => emitted.push(entry));
    fixture.detectChanges();
    const el = fixture.nativeElement as HTMLElement;
    const submit = (value: string) => {
      const input = el.querySelector('input')!;
      input.value = value;
      input.dispatchEvent(new Event('input'));
      el.querySelector('form')!.dispatchEvent(new Event('submit'));
      fixture.detectChanges();
    };
    return { el, submit, emitted };
  }

  it('rechaza valores fuera de rango y decimales para ajustes enteros', () => {
    const form = render('TRIAGE_MAX_ATTEMPTS', '4');
    form.submit('1.5');
    expect(form.el.textContent).toContain('entero');
    form.submit('11');
    expect(form.el.textContent).toContain('entre 1 y 10');
    expect(form.emitted).toEqual([]);
    form.submit('10');
    expect(form.emitted).toEqual([{ key: 'TRIAGE_MAX_ATTEMPTS', value: '10' }]);
  });

  it('exige punto decimal y acepta los límites del umbral', () => {
    const form = render('CONFIDENCE_THRESHOLD', '0.9');
    form.submit('0,5');
    form.submit('1.0000000000000001');
    form.submit('-1e-400');
    expect(form.emitted).toEqual([]);
    form.submit('1');
    expect(form.emitted).toEqual([{ key: 'CONFIDENCE_THRESHOLD', value: '1' }]);
  });

  it('no permite editar claves desconocidas', () => {
    const form = render('UNKNOWN', '12');
    expect(form.el.textContent).toContain('reglas de validación son desconocidas');
    expect(form.el.querySelector('form')).toBeNull();
  });
});
