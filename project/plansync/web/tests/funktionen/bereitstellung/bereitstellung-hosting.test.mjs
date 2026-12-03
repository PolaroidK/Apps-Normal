import test from 'node:test'
import assert from 'node:assert/strict'
import { isAbsolute, join, relative, sep } from 'node:path'
import { REPOSITORY_ROOT, hostingDeployPlan } from '../../../scripts/deploy-hosting.mjs'

const firebaserc = { projects: { default: 'plansync-2b78f' } }

test('rollt nur Hosting aus und übergibt den Build-Ordner im Stamm absolut', () => {
  const plan = hostingDeployPlan({ firebaserc })
  assert.equal(plan.cwd, join(REPOSITORY_ROOT, 'project', 'plansync'))
  assert.ok(isAbsolute(plan.publicDir))
  assert.equal(relative(REPOSITORY_ROOT, plan.publicDir), ['build', 'plansync', 'web'].join(sep))
  assert.deepEqual(plan.args, ['deploy', '--only', 'hosting', '--project', 'plansync-2b78f', '--public', plan.publicDir])
})

test('verwendet ohne Angabe das Standardprojekt aus project/plansync/.firebaserc', () => {
  assert.equal(hostingDeployPlan().project, 'plansync-2b78f')
})

test('ein anderes Projekt ersetzt das Standardprojekt, weitere Argumente bleiben erhalten', () => {
  const plan = hostingDeployPlan({ firebaserc, extraArgs: ['-P', 'demo-plansync-test', '--message', 'Web 4.8'] })
  assert.equal(plan.project, 'demo-plansync-test')
  assert.deepEqual(plan.args.slice(-2), ['--message', 'Web 4.8'])
  assert.equal(plan.args.filter((arg) => arg === '--project').length, 1)
})

test('Ziel und Ausgabeordner lassen sich nicht überschreiben', () => {
  for (const extraArgs of [['--only', 'firestore'], ['--only=functions'], ['--public', 'anders'], ['-p', 'anders'], ['--force']]) {
    assert.throws(() => hostingDeployPlan({ firebaserc, extraArgs }), /vom Skript festgelegt/)
  }
  assert.throws(() => hostingDeployPlan({ firebaserc: { projects: {} } }), /Projektkennung/)
  assert.throws(() => hostingDeployPlan({ firebaserc, extraArgs: ['--project', '../../../x'] }), /Projektkennung/)
})
