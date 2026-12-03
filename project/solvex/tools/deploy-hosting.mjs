import { readFile, mkdir, writeFile } from 'node:fs/promises';
import { fileURLToPath } from 'node:url';
import { resolve } from 'node:path';
import { createRequire } from 'node:module';
import { spawn } from 'node:child_process';

const args = process.argv.slice(2);
if (args.length !== 2 || args[0] !== '--project' || !/^[a-z][a-z0-9-]+$/.test(args[1])) {
  throw new Error('Aufruf: node project/solvex/tools/deploy-hosting.mjs --project <Firebase-Projektkennung>');
}
const projectRoot = fileURLToPath(new URL('../', import.meta.url));
const repositoryRoot = resolve(projectRoot, '../..');
const canonical = JSON.parse(await readFile(new URL('../firebase.json', import.meta.url), 'utf8'));
const publicDirectory = resolve(projectRoot, canonical.hosting.public);
if (publicDirectory !== resolve(repositoryRoot, 'build/solvex/web')) throw new Error('Unerwarteter Hosting-Ausgabeort.');
await readFile(resolve(publicDirectory, 'index.html'));
// Die Firebase CLI benötigt eine eindeutige Hosting-Konfiguration für den Buildbereich.
// Eine abgeleitete lokale Konfiguration erhält den einzigen gepflegten Vertrag.
const temporaryRoot = resolve(repositoryRoot, 'build/solvex/firebase-hosting');
await mkdir(temporaryRoot, { recursive: true });
const configPath = resolve(temporaryRoot, 'firebase.json');
await writeFile(configPath, JSON.stringify({ hosting: { ...canonical.hosting, public: publicDirectory } }, null, 2) + '\n');
const require = createRequire(new URL('../firebase/rules-tests/package.json', import.meta.url));
const cli = require.resolve('firebase-tools/lib/bin/firebase.js');
const child = spawn(process.execPath, [cli, 'deploy', '--project', args[1], '--config', configPath, '--only', 'hosting', '--non-interactive'],
  { cwd: repositoryRoot, stdio: 'inherit', windowsHide: true });
await new Promise((done, fail) => { child.on('error', fail); child.on('exit', code => code === 0 ? done() : fail(new Error(`Hosting-Bereitstellung mit Status ${code} beendet.`))); });
