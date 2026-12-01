/** `POST /api/auth/login` y `/refresh`. */
export interface TokenResponse {
  accessToken: string;
  tokenType: 'Bearer';
  /** Segundos (900 por defecto). */
  expiresIn: number;
  refreshToken: string;
  /** Segundos (7 días por defecto); se renueva en cada refresh. */
  refreshExpiresIn: number;
}

export interface LoginRequest {
  email: string;
  password: string;
}

export type SessionStatus = 'unknown' | 'authenticated' | 'anonymous';

/** Claims del access token. Solo sirven para pintar la interfaz; quien autoriza es el servidor. */
export interface AccessClaims {
  sub: string;
  email?: string;
  roles?: string[];
  sid?: string;
  exp?: number;
  iat?: number;
}

/** Decodifica el payload de un JWT sin validarlo. Devuelve null si no tiene la forma esperada. */
export function decodeClaims(token: string): AccessClaims | null {
  const part = token.split('.')[1];
  if (!part) return null;
  try {
    const base64 = part.replace(/-/g, '+').replace(/_/g, '/');
    const padded = base64 + '='.repeat((4 - (base64.length % 4)) % 4);
    const json = decodeURIComponent(
      Array.from(atob(padded), (c) => '%' + c.charCodeAt(0).toString(16).padStart(2, '0')).join(''),
    );
    const parsed: unknown = JSON.parse(json);
    if (typeof parsed !== 'object' || parsed === null) return null;
    const claims = parsed as Record<string, unknown>;
    if (typeof claims['sub'] !== 'string') return null;
    return {
      sub: claims['sub'],
      email: typeof claims['email'] === 'string' ? claims['email'] : undefined,
      roles: Array.isArray(claims['roles'])
        ? claims['roles'].filter((r): r is string => typeof r === 'string')
        : undefined,
      sid: typeof claims['sid'] === 'string' ? claims['sid'] : undefined,
      exp: typeof claims['exp'] === 'number' ? claims['exp'] : undefined,
      iat: typeof claims['iat'] === 'number' ? claims['iat'] : undefined,
    };
  } catch {
    return null;
  }
}
