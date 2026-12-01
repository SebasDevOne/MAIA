import { HttpHeaders, HttpResponse } from '@angular/common/http';
import { toPage, toParams } from './http';

describe('http util', () => {
  it('toPage lee X-Total-Count', () => {
    const r = new HttpResponse({
      body: [1, 2],
      headers: new HttpHeaders({ 'X-Total-Count': '42' }),
    });
    expect(toPage(r)).toEqual({ items: [1, 2], total: 42 });
  });

  it('toPage sin cabecera usa el largo del arreglo', () => {
    expect(toPage(new HttpResponse({ body: [1] }))).toEqual({ items: [1], total: 1 });
    expect(toPage(new HttpResponse<number[]>({ body: null }))).toEqual({ items: [], total: 0 });
  });

  it('toParams omite vacíos', () => {
    const p = toParams({ a: 'x', b: '', c: null, d: undefined, e: 0, f: false });
    expect(p.keys()).toEqual(['a', 'e', 'f']);
    expect(p.get('e')).toBe('0');
  });
});
