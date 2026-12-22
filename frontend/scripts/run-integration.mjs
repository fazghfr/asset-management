// Starts only disposable H2 data; never connects to the working MySQL database.
import { spawn } from 'node:child_process'
import { randomUUID } from 'node:crypto'
import { createWriteStream, existsSync, mkdirSync } from 'node:fs'
import { fileURLToPath } from 'node:url'
import path from 'node:path'

const root = fileURLToPath(new URL('../', import.meta.url))
const jar = path.resolve(
  root,
  '../backend/target/asset-lending-0.0.1-SNAPSHOT.jar',
)
if (!existsSync(jar)) throw new Error('Build the sibling backend JAR first.')
const apiPort = process.env.E2E_API_PORT || '18086'
const frontendPort = process.env.E2E_FRONTEND_PORT || '5174'
const apiUrl = 'http://localhost:' + apiPort
const frontendUrl = 'http://localhost:' + frontendPort
const java = process.env.JAVA_HOME
  ? path.join(
      process.env.JAVA_HOME,
      'bin',
      process.platform === 'win32' ? 'java.exe' : 'java',
    )
  : 'java'
const env = {
  ...process.env,
  SERVER_PORT: apiPort,
  FRONTEND_ORIGINS: frontendUrl,
  DEMO_ADMIN_PASSWORD: randomUUID(),
  DEMO_USER_PASSWORD: randomUUID(),
  VITE_API_BASE_URL: apiUrl + '/api',
  E2E_API_URL: apiUrl + '/api',
  E2E_FRONTEND_URL: frontendUrl,
}
const children = []
mkdirSync(path.join(root, '.integration'), { recursive: true })
function start(command, args, logName) {
  const log = createWriteStream(path.join(root, '.integration', logName))
  const child = spawn(command, args, {
    cwd: root,
    env,
    windowsHide: true,
    stdio: ['ignore', 'pipe', 'pipe'],
  })
  child.stdout.pipe(log)
  child.stderr.pipe(log)
  child.on('error', (error) => {
    child.startupError = error
  })
  children.push(child)
  return child
}
async function waitFor(url, child) {
  for (let attempt = 0; attempt < 100; attempt++) {
    if (child.startupError) throw child.startupError
    if (child.exitCode !== null)
      throw new Error('Service exited. Inspect .integration logs.')
    try {
      if ((await fetch(url)).ok) return
    } catch {
      /* Starting. */
    }
    await new Promise((resolve) => setTimeout(resolve, 500))
  }
  throw new Error('Startup timed out. Inspect .integration logs.')
}
for (const signal of ['SIGINT', 'SIGTERM']) {
  process.once(signal, () => {
    for (const child of children) if (child.exitCode === null) child.kill()
    process.exit(signal === 'SIGINT' ? 130 : 143)
  })
}
try {
  // Fail if a port belongs to another process instead of testing or stopping it.
  for (const url of [apiUrl + '/actuator/health', frontendUrl]) {
    try {
      await fetch(url)
      throw new Error('Integration port is occupied: ' + url)
    } catch (error) {
      if (error.message.startsWith('Integration port')) throw error
    }
  }
  const backend = start(
    java,
    ['-jar', jar, '--spring.profiles.active=local,demo'],
    'backend.log',
  )
  await waitFor(apiUrl + '/actuator/health', backend)
  const vite = start(
    process.execPath,
    [
      'node_modules/vite/bin/vite.js',
      '--host',
      'localhost',
      '--port',
      frontendPort,
      '--strictPort',
      '--bypass-lock',
    ],
    'vite.log',
  )
  await waitFor(frontendUrl, vite)
  const tests = spawn(
    process.execPath,
    ['node_modules/@playwright/test/cli.js', 'test'],
    { cwd: root, env, windowsHide: true, stdio: 'inherit' },
  )
  children.push(tests)
  const code = await new Promise((resolve, reject) => {
    tests.on('exit', resolve)
    tests.on('error', reject)
  })
  process.exitCode = code ?? 1
} finally {
  for (const child of children.reverse()) {
    if (child.exitCode === null) {
      child.kill()
      await Promise.race([
        new Promise((resolve) => child.on('exit', resolve)),
        new Promise((resolve) => setTimeout(resolve, 3000)),
      ])
    }
  }
}
