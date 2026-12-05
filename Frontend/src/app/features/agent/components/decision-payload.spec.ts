import { TestBed } from '@angular/core/testing';
import { AgentDecision } from '../models/agent.models';
import { DecisionPayload } from './decision-payload';

describe('DecisionPayload', () => {
  const decision: AgentDecision = {
    id: 1,
    ticketId: 2,
    type: 'TRIAGE',
    justification: '',
    confidence: 0.9,
    reviewStatus: 'PENDING',
    createdAt: '2026-01-01T00:00:00Z',
    payload: {},
  };

  it('muestra datos tipados y usa respaldo cuando el payload no cumple el formato', () => {
    const fixture = TestBed.createComponent(DecisionPayload);
    fixture.componentRef.setInput('decision', {
      ...decision,
      payload: { categoryName: 'Redes', priorityName: 'HIGH', urgency: 3 },
    });
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Redes');
    fixture.componentRef.setInput('decision', {
      ...decision,
      payload: { categoryName: ['no confiable'], priorityName: 'HIGH' },
    });
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Detalles adicionales');
    expect(fixture.nativeElement.textContent).toContain('no confiable');
  });
});
