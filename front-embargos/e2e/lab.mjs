import { generateKeyPairSync, randomBytes } from 'node:crypto';
import { execFileSync } from 'node:child_process';
import { existsSync, readFileSync, writeFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { dirname, resolve } from 'node:path';

const directory = dirname(fileURLToPath(import.meta.url));
const envFile = resolve(directory, '.env');
const root = resolve(directory, '../..');
export const gateway = 'http://localhost:8080';
const mailpit = 'http://localhost:18025';
const labProject = 'surtiensambles-security-g4';

export function secrets() {
  return Object.fromEntries(readFileSync(envFile, 'utf8').trim().split(/\r?\n/).map(line => {
    const index = line.indexOf('=');
    return [line.slice(0, index), line.slice(index + 1)];
  }));
}

function makeSecrets() {
  if (existsSync(envFile)) return;
  const { privateKey, publicKey } = generateKeyPairSync('rsa', { modulusLength: 2048 });
  const values = {
    DB_PASSWORD: randomBytes(24).toString('hex'),
    JWT_PRIVATE_KEY_BASE64: privateKey.export({ format: 'der', type: 'pkcs8' }).toString('base64'),
    JWT_PUBLIC_KEY_BASE64: publicKey.export({ format: 'der', type: 'spki' }).toString('base64'),
    OTP_PEPPER: randomBytes(32).toString('hex'),
    G4_TEST_PASSWORD: `Aa1!${randomBytes(18).toString('hex')}`,
  };
  writeFileSync(envFile, Object.entries(values).map(([key, value]) => `${key}=${value}`).join('\n') + '\n', { mode: 0o600, flag: 'wx' });
}

function linuxPath(path) {
  if (process.platform !== 'win32') return path;
  return execFileSync('wsl.exe', ['-d', 'Ubuntu', '--', 'wslpath', '-a', path.replaceAll('\\', '/')], { encoding: 'utf8' }).trim();
}

export function compose(args, { input, mfa = false, quiet = false } = {}) {
  const options = ['compose', '--env-file', linuxPath(envFile), '-p', labProject, '-f', linuxPath(resolve(directory, 'compose.yaml')), ...args];
  const executable = process.platform === 'win32' ? 'wsl.exe' : 'docker';
  const command = process.platform === 'win32'
    ? ['-d', 'Ubuntu', '--', 'env', `G4_MFA_ENABLED=${mfa}`, 'docker', ...options] : options;
  return execFileSync(executable, command, {
    input, encoding: 'utf8', env: { ...process.env, G4_MFA_ENABLED: String(mfa) },
    stdio: [input === undefined ? 'ignore' : 'pipe', quiet ? 'pipe' : 'inherit', 'inherit'],
  });
}

const delay = ms => new Promise(resolve => setTimeout(resolve, ms));
export async function waitReady() {
  for (let attempt = 0; attempt < 60; attempt++) {
    try {
      const health = await fetch(`${gateway}/actuator/health`, { signal: AbortSignal.timeout(2000) });
      const auth = await fetch(`${gateway}/api/auth/login`, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: '{}', signal: AbortSignal.timeout(2000) });
      if (health.ok && auth.status === 400) return;
    } catch { /* readiness polling */ }
    await delay(1000);
  }
  throw new Error('The isolated Gateway/ms-auth stack did not become ready');
}

export async function inbox(email, subject, excluded = []) {
  for (let attempt = 0; attempt < 30; attempt++) {
    const response = await fetch(`${mailpit}/api/v1/messages`);
    if (response.ok) {
      const { messages } = await response.json();
      const entry = messages.find(message => message.Subject === subject && !excluded.includes(message.ID)
        && message.To.some(recipient => recipient.Address === email));
      if (entry) {
        const message = await (await fetch(`${mailpit}/api/v1/message/${entry.ID}`)).json();
        return { id: entry.ID, text: message.Text };
      }
    }
    await delay(300);
  }
  throw new Error('Expected local SMTP message was not received');
}

export async function api(path, method = 'GET', body, token) {
  return fetch(`${gateway}${path}`, {
    method,
    headers: { ...(body === undefined ? {} : { 'Content-Type': 'application/json' }), ...(token ? { Authorization: `Bearer ${token}` } : {}) },
    body: body === undefined ? undefined : JSON.stringify(body),
    signal: AbortSignal.timeout(15000),
  });
}

export function sql(statement) {
  return compose(['exec', '-T', 'postgres', 'psql', '-X', '-v', 'ON_ERROR_STOP=1', '-U', 'g4_security', '-d', 'g4_security', '-At'], { input: statement, quiet: true });
}

async function seed() {
  const password = secrets().G4_TEST_PASSWORD;
  for (const username of ['g4admin', 'g4limited', 'g4mfa', 'g4restricted']) {
    const email = `${username}@example.test`;
    if (sql(`SELECT count(*) FROM usuario WHERE username='${username}';`).trim() === '0') {
      const registration = await api('/api/auth/register', 'POST', { username, email, password });
      if (registration.status !== 201) throw new Error(`Registration failed: HTTP ${registration.status}`);
    }
    if (sql(`SELECT count(*) FROM usuario WHERE username='${username}' AND email_verified_at IS NOT NULL;`).trim() === '1') continue;
    const verification = await api('/api/auth/email/verification', 'POST', { email });
    if (verification.status !== 202) throw new Error('Email verification request failed');
    const message = await inbox(email, 'Verify your email address');
    const token = message.text.match(/confirmation endpoint:\s*([A-Za-z0-9_-]{32,256})/)?.[1];
    if (!token) throw new Error('Verification mail format unexpected');
    const confirmation = await api('/api/auth/email/verification/confirm', 'POST', { token });
    if (!confirmation.ok) throw new Error('Email verification failed');
  }
  // Bootstrap the first administrative role only inside this isolated database.
  sql(`BEGIN;
    INSERT INTO rol(code,nombre) VALUES ('G4_ADMIN','G4 test administrator'),('G4_READER','G4 test reader') ON CONFLICT (code) DO NOTHING;
    INSERT INTO permiso(code,nombre) SELECT code,code FROM unnest(ARRAY['ROLE_READ','ROLE_MANAGE','PERMISSION_READ','PERMISSION_MANAGE','USER_READ','USER_ROLE_MANAGE']) AS code ON CONFLICT (code) DO NOTHING;
    INSERT INTO rol_permiso(rol_id,permiso_id) SELECT r.id,p.id FROM rol r CROSS JOIN permiso p WHERE r.code='G4_ADMIN' OR (r.code='G4_READER' AND p.code='ROLE_READ') ON CONFLICT DO NOTHING;
    INSERT INTO usuario_rol(usuario_id,rol_id) SELECT u.id,r.id FROM usuario u CROSS JOIN rol r WHERE u.username='g4admin' AND r.code='G4_ADMIN' ON CONFLICT DO NOTHING;
    DELETE FROM usuario_rol WHERE usuario_id=(SELECT id FROM usuario WHERE username='g4limited') AND rol_id=(SELECT id FROM rol WHERE code='G4_READER');
    UPDATE usuario SET status='DISABLED' WHERE username='g4restricted';
    COMMIT;`);
  console.log('Four synthetic accounts prepared; administrative permissions bootstrapped in isolated DB.');
}

export async function setMfa(enabled) {
  compose(['up', '-d', 'postgres', 'mailpit'], { mfa: enabled });
  compose(['up', '-d', '--no-deps', 'ms-auth', 'gateway'], { mfa: enabled });
  await waitReady();
}

async function regressAuth() {
  const database = `auth_r_it_g4_${randomBytes(5).toString('hex')}`;
  sql(`CREATE DATABASE ${database};`);
  const java = 'C:\\Program Files\\Java\\jdk-21.0.10';
  const env = { ...process.env, JAVA_HOME: java, PATH: `${java}\\bin;${process.env.PATH}`,
    MSAUTH_PG_IT: 'true', DB_HOST: '127.0.0.1', DB_PORT: '55432', DB_USER: 'g4_security', DB_NAME: database, DB_PASSWORD: secrets().DB_PASSWORD };
  execFileSync('cmd.exe', ['/d', '/c', 'mvnw.cmd', 'test'], { cwd: resolve(root, 'ms-auth'), env, stdio: 'inherit' });
}

async function main() {
  const command = process.argv[2];
  if (command === 'start') {
    makeSecrets();
    compose(['config', '--quiet']);
    compose(['up', '-d', '--build', '--wait', '--wait-timeout', '120']);
    await waitReady();
    await seed();
  } else if (command === 'seed') await seed();
  else if (command === 'stop') compose(['stop']);
  else if (command === 'mfa-on') await setMfa(true);
  else if (command === 'mfa-off') await setMfa(false);
  else if (command === 'regression-auth') await regressAuth();
  else throw new Error('Use start, seed, stop, mfa-on, mfa-off or regression-auth');
}

if (process.argv[1] && resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
  main().catch(error => { console.error(error.message); process.exitCode = 1; });
}
