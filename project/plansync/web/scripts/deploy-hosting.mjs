/**
 * Rollt den geprüften Web-Build auf Firebase Hosting aus.
 *
 * Alle Build-Ausgaben liegen laut Projektregeln unter build/ im Repository-Stamm,
 * firebase.json dagegen unter project/plansync/. Die Firebase CLI lehnt den relativen
 * Pfad ../../build/plansync/web als „outside of project directory“ ab. Dieses Skript übergibt
 * deshalb den absoluten Pfad per --public; Header, Rewrites und Cache-Regeln
 * kommen unverändert aus project/plansync/firebase.json.
 *
 * Aufruf über `npm run deploy:hosting` (prüft und baut vorher). Weitere
 * Argumente werden an die CLI durchgereicht, z. B. `-- --project <id>`.
 * Ausgerollt wird nur Hosting, niemals Regeln oder Functions.
 */
import { spawnSync } from 'node:child_process'
import { existsSync, readFileSync } from 'node:fs'
import { createRequire } from 'node:module'
import { join, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'

export const REPOSITORY_ROOT = fileURLToPath(new URL('../../../../', import.meta.url))
const PROJECT_ID = /^[a-z][a-z0-9-]{4,29}$/

/** Bestimmt Arbeitsverzeichnis, Ausgabeordner und CLI-Argumente ohne Nebenwirkungen. */
export function hostingDeployPlan({ root = REPOSITORY_ROOT, extraArgs = [], firebaserc } = {}) {
  const projectDir = join(root, 'project', 'plansync')
  const publicDir = resolve(root, 'build', 'plansync', 'web')
  const projectIndex = extraArgs.findIndex((arg) => arg === '--project' || arg === '-P')
  const configured = firebaserc ?? JSON.parse(readFileSync(join(projectDir, '.firebaserc'), 'utf8'))
  const project = projectIndex >= 0 ? extraArgs[projectIndex + 1] : configured.projects?.default
  if (!PROJECT_ID.test(project || '')) throw new Error(`Ungültige Firebase-Projektkennung: ${project || '(fehlt)'}`)
  const forbidden = ['--only', '--public', '-p', '--force']
  const blocked = extraArgs.find((arg) => forbidden.includes(arg) || arg.startsWith('--only=') || arg.startsWith('--public='))
  if (blocked) throw new Error(`${blocked} wird vom Skript festgelegt und darf nicht übergeben werden.`)
  const passThrough = projectIndex >= 0 ? extraArgs.filter((_, index) => index !== projectIndex && index !== projectIndex + 1) : extraArgs
  return {
    cwd: projectDir,
    publicDir,
    project,
    args: ['deploy', '--only', 'hosting', '--project', project, '--public', publicDir, ...passThrough],
  }
}

/** Firebase CLI in der festgelegten Version aus project/plansync/firebase/tests. */
function firebaseCli(root) {
  try {
    return createRequire(join(root, 'project', 'plansync', 'firebase', 'tests', 'package.json')).resolve('firebase-tools/lib/bin/firebase.js')
  } catch {
    throw new Error('Firebase CLI nicht gefunden. Bitte zuerst in project/plansync/firebase/tests `npm ci --engine-strict` ausführen.')
  }
}

function main() {
  const plan = hostingDeployPlan({ extraArgs: process.argv.slice(2) })
  if (!existsSync(join(plan.publicDir, 'index.html'))) {
    throw new Error(`Kein Web-Build in ${plan.publicDir}. Bitte zuerst \`npm run build\` ausführen.`)
  }
  console.log(`Firebase Hosting: Projekt ${plan.project}, Ausgabe ${plan.publicDir}`)
  const result = spawnSync(process.execPath, [firebaseCli(REPOSITORY_ROOT), ...plan.args], { cwd: plan.cwd, stdio: 'inherit' })
  process.exitCode = result.status ?? 1
}

if (process.argv[1] && resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
  try {
    main()
  } catch (error) {
    console.error(error.message)
    process.exitCode = 1
  }
}
