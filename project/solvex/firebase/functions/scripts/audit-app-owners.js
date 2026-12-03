#!/usr/bin/env node
const { initializeApp, getApps } = require("firebase-admin/app");
const { getAuth } = require("firebase-admin/auth");
const { getFirestore } = require("firebase-admin/firestore");

const fs = require("fs");

const parseArgs = (argv) => {
  const options = {
    apply: false,
    mappingPath: null,
    projectId: null,
  };

  for (let index = 0; index < argv.length; index += 1) {
    const arg = argv[index];
    if (arg === "--apply") {
      options.apply = true;
    } else if (arg === "--mapping") {
      options.mappingPath = argv[index + 1];
      index += 1;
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
  npm run audit:app-owners -- [--project solvex-ba8d1] [--mapping ./owner-map.json]
  npm run backfill:app-owners -- [--project solvex-ba8d1] [--mapping ./owner-map.json]

The audit is read-only by default. Use --apply to write missing ownerUid/ownerEmail values.

Optional mapping file format:
{
  "apps": {
    "firestoreDocumentIdOrPackageName": {
      "ownerEmail": "admin@example.com",
      "ownerUid": "optional-known-uid"
    }
  }
}
`);
};

const loadMapping = (mappingPath) => {
  if (!mappingPath) return {};
  const raw = fs.readFileSync(mappingPath, "utf8");
  const parsed = JSON.parse(raw);
  return parsed.apps || parsed;
};

const normalizeEmail = (value) =>
  typeof value === "string" ? value.trim().toLowerCase() : "";

const firstMappingForApp = (mapping, appId, data) => {
  const keys = [appId, data.packageName, data.appName]
    .filter(Boolean)
    .map((value) => String(value).trim());

  for (const key of keys) {
    if (mapping[key]) return mapping[key];
  }

  return null;
};

const initFirebase = (projectId) => {
  if (getApps().length > 0) return;
  initializeApp(projectId ? { projectId } : undefined);
};

const getAuthUserByUid = async (uid) => {
  if (!uid) return null;
  try {
    return await getAuth().getUser(uid);
  } catch (error) {
    return null;
  }
};

const getAuthUserByEmail = async (email) => {
  if (!email) return null;
  try {
    return await getAuth().getUserByEmail(email);
  } catch (error) {
    return null;
  }
};

const run = async () => {
  const options = parseArgs(process.argv.slice(2));
  if (options.help) {
    printHelp();
    return;
  }

  const mapping = loadMapping(options.mappingPath);
  initFirebase(options.projectId);

  const db = getFirestore();
  const snapshot = await db.collection("apps").get();
  const report = [];
  let writableFixCount = 0;
  let appliedFixCount = 0;

  for (const doc of snapshot.docs) {
    const data = doc.data();
    const mappedOwner = firstMappingForApp(mapping, doc.id, data);
    const ownerEmail = normalizeEmail(data.ownerEmail || mappedOwner?.ownerEmail);
    let ownerUid = data.ownerUid || mappedOwner?.ownerUid || "";
    let authUser = ownerUid ? await getAuthUserByUid(ownerUid) : null;

    if (!authUser && ownerEmail) {
      authUser = await getAuthUserByEmail(ownerEmail);
      ownerUid = authUser?.uid || ownerUid;
    }

    const resolvedEmail = normalizeEmail(authUser?.email || ownerEmail);
    const updates = {};
    const issues = [];

    if (!data.ownerUid && ownerUid) {
      updates.ownerUid = ownerUid;
    }
    if (!data.ownerEmail && resolvedEmail) {
      updates.ownerEmail = resolvedEmail;
    }

    if (!ownerUid && !resolvedEmail) {
      issues.push("missing-owner");
    } else if (!authUser) {
      issues.push("owner-not-found-in-auth");
    }

    if (data.ownerUid && authUser && data.ownerUid !== authUser.uid) {
      issues.push("ownerUid-mismatch");
    }
    if (data.ownerEmail && resolvedEmail && normalizeEmail(data.ownerEmail) !== resolvedEmail) {
      issues.push("ownerEmail-mismatch");
    }

    let ownerRole = null;
    if (ownerUid) {
      const userDoc = await db.collection("users").doc(ownerUid).get();
      ownerRole = userDoc.exists ? userDoc.get("role") || null : null;
      if (ownerRole !== "admin") {
        issues.push(userDoc.exists ? "owner-is-not-admin" : "owner-user-doc-missing");
      }
    }

    if (Object.keys(updates).length > 0) {
      writableFixCount += 1;
      if (options.apply) {
        await doc.ref.update(updates);
        appliedFixCount += 1;
      }
    }

    report.push({
      id: doc.id,
      appName: data.appName || "",
      packageName: data.packageName || "",
      currentOwnerUid: data.ownerUid || "",
      currentOwnerEmail: data.ownerEmail || "",
      resolvedOwnerUid: ownerUid || "",
      resolvedOwnerEmail: resolvedEmail || "",
      ownerRole,
      updates,
      issues,
    });
  }

  const unresolved = report.filter((item) => item.issues.length > 0);
  const needsBackfill = report.filter((item) => Object.keys(item.updates).length > 0);

  console.log(JSON.stringify({
    mode: options.apply ? "apply" : "dry-run",
    checkedApps: report.length,
    appsWithIssues: unresolved.length,
    appsWithBackfill: needsBackfill.length,
    writableFixCount,
    appliedFixCount,
    unresolved,
    needsBackfill,
  }, null, 2));

  if (unresolved.length > 0) {
    process.exitCode = 2;
  }
};

run().catch((error) => {
  console.error(error);
  process.exit(1);
});
