#!/usr/bin/env node
const { initializeApp, getApps } = require("firebase-admin/app");
const { getFirestore } = require("firebase-admin/firestore");

/**
 * Prüft und ergänzt das Feld `areaId` aller App-Dokumente und normalisiert die
 * E-Mail-Adressen in den Bereichsdokumenten.
 *
 * Hintergrund: Seit der Einführung von Bereichen mit eingeschränktem Zugang
 * entscheidet `areaId` darüber, wer einen App-Eintrag sehen darf. Der leere Text
 * heißt "für alle sichtbar".
 *
 * Das ist kein Schönheitsfehler, sondern eine Voraussetzung: Firestore-Regeln
 * filtern nicht. Die Clients fragen `apps` mit `where('areaId', '==', …)` ab.
 * Ein Dokument ohne das Feld taucht in keiner dieser Abfragen auf und wäre im
 * Store schlicht verschwunden. Deshalb MUSS dieser Lauf vor dem Deploy der
 * neuen Regeln durch sein.
 *
 * Zusätzlich geprüft wird, ob jede gesetzte `areaId` auf einen existierenden
 * Bereich zeigt. Eine verwaiste Kennung versteckt den Eintrag dauerhaft, denn
 * niemand kann für einen gelöschten Bereich freigeschaltet sein.
 *
 * Die Adressen in `memberEmails` müssen kleingeschrieben sein: Die Cloud
 * Function sucht mit `array-contains`, und das vergleicht zeichengenau.
 *
 * Der Lauf ist standardmäßig schreibfrei. Erst --apply ändert Daten.
 */


const PUBLIC_AREA = "";

const parseArgs = (argv) => {
  const options = { apply: false, projectId: null, help: false };

  for (let index = 0; index < argv.length; index += 1) {
    const arg = argv[index];
    if (arg === "--apply") {
      options.apply = true;
    } else if (arg === "--project") {
      options.projectId = argv[index + 1];
      index += 1;
    } else if (arg === "--help" || arg === "-h") {
      options.help = true;
    } else {
      throw new Error(`Unknown argument: ${arg}`);
    }
  }

  return options;
};

const printHelp = () => {
  console.log(`
Usage:
  npm run audit:app-areas   -- [--project solvex-ba8d1]
  npm run backfill:app-areas -- [--project solvex-ba8d1]

Der Audit ist schreibfrei. Erst --apply schreibt.

Ergebnis je App:
  ok       areaId ist gesetzt und gültig
  missing  areaId fehlt, wird auf den offenen Bestand gesetzt
  orphan   areaId zeigt auf einen Bereich, den es nicht gibt

Verwaiste Kennungen werden NICHT automatisch geändert: Ob der Eintrag offen
werden soll oder der Bereich neu anzulegen ist, kann nur ein Mensch entscheiden.
`);
};

const initFirebase = (projectId) => {
  if (getApps().length > 0) return;
  initializeApp(projectId ? { projectId } : undefined);
};

const run = async () => {
  const options = parseArgs(process.argv.slice(2));
  if (options.help) {
    printHelp();
    return;
  }

  initFirebase(options.projectId);
  const db = getFirestore();

  const areaSnapshot = await db.collection("appAreas").get();
  const knownAreas = new Set(areaSnapshot.docs.map((doc) => doc.id));

  // E-Mail-Adressen kleinschreiben, sonst findet array-contains sie nicht.
  const emailFixes = [];
  for (const doc of areaSnapshot.docs) {
    const current = Array.isArray(doc.data().memberEmails) ? doc.data().memberEmails : [];
    const normalized = [...new Set(
      current.map((value) => String(value || "").trim().toLowerCase()).filter(Boolean)
    )].sort();
    const unchanged = current.length === normalized.length
      && current.every((value, index) => value === normalized[index]);
    if (unchanged) continue;

    emailFixes.push({ areaId: doc.id, from: current, to: normalized });
    if (options.apply) {
      await doc.ref.update({ memberEmails: normalized });
    }
  }

  const appSnapshot = await db.collection("apps").get();
  const missing = [];
  const orphans = [];
  let ok = 0;
  let appliedCount = 0;

  for (const doc of appSnapshot.docs) {
    const data = doc.data();
    const value = data.areaId;

    if (typeof value !== "string") {
      missing.push({
        id: doc.id,
        appName: data.appName || "",
        packageName: data.packageName || "",
      });
      if (options.apply) {
        await doc.ref.update({ areaId: PUBLIC_AREA });
        appliedCount += 1;
      }
      continue;
    }

    if (value !== PUBLIC_AREA && !knownAreas.has(value)) {
      orphans.push({
        id: doc.id,
        appName: data.appName || "",
        packageName: data.packageName || "",
        areaId: value,
      });
      continue;
    }

    ok += 1;
  }

  console.log(JSON.stringify({
    mode: options.apply ? "apply" : "dry-run",
    knownAreas: [...knownAreas],
    checkedApps: appSnapshot.size,
    ok,
    missing,
    orphans,
    appliedCount,
    emailFixes,
  }, null, 2));

  // Verwaiste Kennungen verstecken Einträge dauerhaft und müssen von Hand
  // aufgelöst werden.
  if (orphans.length > 0) {
    process.exitCode = 2;
  }
};

run().catch((error) => {
  console.error(error);
  process.exit(1);
});
