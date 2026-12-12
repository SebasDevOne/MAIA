import { spawnSync } from 'node:child_process';
import { resolve } from 'node:path';

const apiUrl = (process.env.MAIA_API_URL ?? '/api').trim().replace(/\/+$/, '');

if (!apiUrl || apiUrl.startsWith('//')) {
  throw new Error('MAIA_API_URL must be a non-empty path or an absolute HTTPS URL.');
}

if (!apiUrl.startsWith('/')) {
  let parsedUrl;
  try {
    parsedUrl = new URL(apiUrl);
  } catch {
    throw new Error('MAIA_API_URL must be a non-empty path or an absolute HTTPS URL.');
  }
  if (parsedUrl.protocol !== 'https:' || parsedUrl.username || parsedUrl.password || parsedUrl.search || parsedUrl.hash) {
    throw new Error('MAIA_API_URL must use HTTPS and must not contain credentials, a query, or a fragment.');
  }
}

const cli = resolve('node_modules', '@angular', 'cli', 'bin', 'ng.js');
const result = spawnSync(
  process.execPath,
  [cli, 'build', '--define', `__MAIA_API_URL__=${JSON.stringify(apiUrl)}`],
  { stdio: 'inherit' },
);

if (result.error) {
  throw result.error;
}

process.exitCode = result.status ?? 1;
