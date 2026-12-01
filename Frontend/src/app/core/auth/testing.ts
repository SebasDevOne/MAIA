import { TokenResponse } from './auth.models';

/** JWT falso (sin firma válida) con `exp` en segundos desde ahora. Solo para pruebas. */
export function fakeJwt(name: string, expiresInSec = 900, roles = ['CUSTOMER']): string {
  const enc = (o: object) =>
    btoa(JSON.stringify(o)).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
  const now = Math.floor(Date.now() / 1000);
  return `${enc({ alg: 'HS256' })}.${enc({ sub: '7', roles, sid: name, iat: now, exp: now + expiresInSec })}.sig-${name}`;
}

export function fakeTokens(name: string, refresh: string, expiresInSec = 900): TokenResponse {
  return {
    accessToken: fakeJwt(name, expiresInSec),
    tokenType: 'Bearer',
    expiresIn: expiresInSec,
    refreshToken: refresh,
    refreshExpiresIn: 604800,
  };
}

/** Deja correr promesas y microtareas pendientes. */
export const settle = () => new Promise<void>((resolve) => setTimeout(resolve, 0));
