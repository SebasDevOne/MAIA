import { JsonPipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { AgentDecision } from '../models/agent.models';

interface Field {
  label: string;
  value: string | number | boolean | null;
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null && !Array.isArray(value);
}

function scalar(value: unknown): value is string | number | boolean | null {
  return (
    value === null ||
    typeof value === 'string' ||
    typeof value === 'boolean' ||
    (typeof value === 'number' && Number.isFinite(value))
  );
}

@Component({
  selector: 'app-decision-payload',
  imports: [JsonPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (fields(); as details) {
      <dl class="mt-2 grid grid-cols-[auto_1fr] gap-x-3 gap-y-1 text-sm">
        @for (field of details; track field.label) {
          <dt class="text-muted">{{ field.label }}</dt>
          <dd class="break-words">{{ field.value === null ? 'No disponible' : field.value }}</dd>
        }
      </dl>
    } @else {
      <p class="text-muted mt-2 text-sm">Detalles adicionales de la decisión:</p>
      <pre
        class="bg-surface-alt mt-1 overflow-x-auto rounded p-2 text-xs whitespace-pre-wrap break-words"
        >{{ decision().payload | json }}</pre>
    }
  `,
})
export class DecisionPayload {
  readonly decision = input.required<AgentDecision>();

  protected readonly fields = computed<Field[] | null>(() => {
    const { type, payload } = this.decision();
    if (!isRecord(payload)) return null;
    let keys: [string, string][];
    switch (type) {
      case 'TRIAGE':
        if (payload['source'] === 'FALLBACK' && typeof payload['failure'] === 'string') {
          keys = [
            ['source', 'Origen'],
            ['failure', 'Motivo'],
            ['provisionalSlaPriority', 'SLA provisional'],
          ];
        } else if (
          typeof payload['categoryName'] === 'string' &&
          typeof payload['priorityName'] === 'string'
        ) {
          keys = [
            ['categoryName', 'Categoría'],
            ['priorityName', 'Prioridad'],
            ['urgency', 'Urgencia'],
            ['impact', 'Impacto'],
            ['score', 'Puntaje'],
            ['factor', 'Factor de cliente'],
          ];
        } else return null;
        break;
      case 'ASSIGNMENT':
      case 'REASSIGNMENT':
      case 'ESCALATION':
        if (
          !('technicianId' in payload) ||
          !(payload['technicianId'] === null || typeof payload['technicianId'] === 'number')
        )
          return null;
        keys = [
          ['technicianId', 'Técnico'],
          ['technicianLoad', 'Carga'],
          ['technicianCapacity', 'Capacidad'],
          ['requiredSupportLevel', 'Nivel requerido'],
          ['autoReassignmentCount', 'Reasignaciones'],
          ['reason', 'Motivo'],
        ];
        break;
      case 'HANDOFF':
        if (typeof payload['reason'] !== 'string') return null;
        keys = [
          ['reason', 'Motivo'],
          ['autoReassignmentCount', 'Reasignaciones'],
          ['requiredSupportLevel', 'Nivel requerido'],
        ];
        break;
      default:
        return null;
    }
    const result: Field[] = [];
    for (const [key, label] of keys) {
      if (!(key in payload)) continue;
      const value = payload[key];
      if (!scalar(value)) return null;
      result.push({ label, value });
    }
    return result;
  });
}
