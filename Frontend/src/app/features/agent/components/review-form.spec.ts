import { TestBed } from '@angular/core/testing';
import { ReviewRequest } from '../models/agent.models';
import { ReviewForm } from './review-form';

describe('ReviewForm', () => {
  function render(categoryId: number | null, priorityId: number | null) {
    const fixture = TestBed.createComponent(ReviewForm);
    fixture.componentRef.setInput('decisionId', 5);
    fixture.componentRef.setInput('currentCategoryId', categoryId);
    fixture.componentRef.setInput('currentPriorityId', priorityId);
    fixture.componentRef.setInput('categories', [{ id: 2, name: 'Redes', description: null }]);
    fixture.componentRef.setInput('priorities', [{ id: 3, name: 'HIGH', level: 3 }]);
    const emitted: ReviewRequest[] = [];
    fixture.componentInstance.review.subscribe((request) => emitted.push(request));
    fixture.detectChanges();
    const el = fixture.nativeElement as HTMLElement;
    const select = (id: string, index: number) => {
      const element = el.querySelector<HTMLSelectElement>(`#${id}`)!;
      element.selectedIndex = index;
      element.dispatchEvent(new Event('change'));
      fixture.detectChanges();
    };
    const submit = () => {
      el.querySelector('form')!.dispatchEvent(new Event('submit'));
      fixture.detectChanges();
    };
    return { el, select, submit, emitted };
  }

  it('confirma solo cuando el ticket tiene categoría y prioridad', () => {
    const unclassified = render(null, null);
    unclassified.submit();
    expect(unclassified.emitted).toEqual([]);
    expect(unclassified.el.textContent).toContain('debes corregirlo');

    const classified = render(2, 3);
    classified.submit();
    expect(classified.emitted).toEqual([{ action: 'CONFIRMED' }]);
  });

  it('exige categoría y prioridad al corregir un ticket sin clasificación', () => {
    const form = render(null, null);
    form.select('review-action-5', 1);
    form.submit();
    expect(form.emitted).toEqual([]);
    expect(form.el.textContent).toContain('Selecciona una categoría activa');
    expect(form.el.textContent).toContain('Selecciona una prioridad válida');
    form.select('review-category-5', 1);
    form.select('review-priority-5', 1);
    form.submit();
    expect(form.emitted).toEqual([{ action: 'CORRECTED', categoryId: 2, priorityId: 3 }]);
  });

  it('permite conservar la prioridad existente al corregir', () => {
    const form = render(2, 3);
    form.select('review-action-5', 1);
    form.select('review-category-5', 1);
    form.submit();
    expect(form.emitted).toEqual([{ action: 'CORRECTED', categoryId: 2 }]);
  });
});
