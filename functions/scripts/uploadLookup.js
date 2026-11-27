"use strict";

/**
 * Pilot: upload a customer's product sheet so their phones can scan a tag and
 * see its details, without the customer ever handling a file.
 *
 *   node scripts/uploadLookup.js --company owner@shop.in --file "C:\\path\\products.xlsx"
 *   node scripts/uploadLookup.js --company owner@shop.in --check
 *   node scripts/uploadLookup.js --company owner@shop.in --clear
 *
 * The sheet needs one column named EPC (or "EPC Code", "Tag ID", "RFID").
 * Every other column becomes a labelled line on the phone, in the sheet's own
 * order, so the customer's file is used as it arrives.
 *
 * Each row is written to companies/{id}/lookup_products/{EPC}. Uploading
 * again replaces the rows in the new file and leaves the rest, so a corrected
 * sheet can simply be uploaded over the old one; --clear removes them all.
 *
 * This is a stop-gap for the pilot. Once the customer's products are properly
 * enrolled, clear the collection and drop the Product Lookup screen.
 *
 * Options:
 *   --key <file>   Service account key (default C:\\Users\\Microsoft\\firebase-keys\\tagscout-in-admin.json)
 *   --yes          Don't ask for confirmation
 */

const fs = require("fs");
const readline = require("readline");
const { initializeApp, cert, getApps } = require("firebase-admin/app");
const { getAuth } = require("firebase-admin/auth");
const { getFirestore, FieldValue } = require("firebase-admin/firestore");
const ExcelJS = require("exceljs");

const COLLECTION = "lookup_products";
const EPC_HEADERS = new Set(["epc", "epc code", "epc_code", "epcid", "epc id", "tag id", "tag", "rfid", "rfid code"]);
const FLAGS = new Set(["--yes", "--check", "--clear"]);

function parseArgs(argv) {
  const args = { key: "C:\\Users\\Microsoft\\firebase-keys\\tagscout-in-admin.json" };
  for (let i = 0; i < argv.length; i++) {
    const a = argv[i];
    if (!a.startsWith("--")) throw new Error(`Unexpected '${a}'`);
    const name = a.slice(2).replace(/-([a-z])/g, (_, c) => c.toUpperCase());
    if (FLAGS.has(a)) args[name] = true;
    else {
      const value = argv[++i];
      if (value === undefined || value.startsWith("--")) throw new Error(`${a} needs a value`);
      args[name] = value;
    }
  }
  return args;
}

function open(args) {
  if (!fs.existsSync(args.key)) throw new Error(`Key not found: ${args.key}`);
  const key = JSON.parse(fs.readFileSync(args.key, "utf8"));
  if (getApps().length === 0) initializeApp({ credential: cert(key), projectId: key.project_id });
  return { auth: getAuth(), db: getFirestore(), projectId: key.project_id };
}

/** Accepts the owner's email or the company id, like snaAdmin.js does. */
async function companyIdOf(auth, db, companyArg) {
  if (!companyArg.includes("@")) {
    const doc = await db.collection("companies").doc(companyArg).get();
    if (!doc.exists) throw new Error(`No company with id ${companyArg}`);
    return companyArg;
  }
  const user = await auth.getUserByEmail(companyArg).catch(() => null);
  if (!user) throw new Error(`No login for ${companyArg}`);
  const companyId = user.customClaims && user.customClaims.companyId;
  if (!companyId) throw new Error(`${companyArg} isn't in a company yet`);
  return companyId;
}

async function confirm(question) {
  const rl = readline.createInterface({ input: process.stdin, output: process.stdout });
  const answer = await new Promise((done) => rl.question(`${question} [y/N] `, done));
  rl.close();
  return answer.trim().toLowerCase() === "y";
}

/** Cell text as a person would read it in Excel. */
function cellText(cell) {
  const value = cell && cell.value;
  if (value === null || value === undefined) return "";
  if (typeof value === "object") {
    if (value.text) return String(value.text).trim();
    if (value.result !== undefined) return String(value.result).trim();
    if (value.richText) return value.richText.map((part) => part.text).join("").trim();
    if (value instanceof Date) return value.toISOString().slice(0, 10);
    return "";
  }
  return String(value).trim();
}

async function readSheet(file) {
  if (!fs.existsSync(file)) throw new Error(`File not found: ${file}`);
  const workbook = new ExcelJS.Workbook();
  await workbook.xlsx.readFile(file);
  const sheet = workbook.worksheets[0];
  if (!sheet) throw new Error("The workbook has no sheets.");

  const headerRow = sheet.getRow(1);
  const headers = [];
  headerRow.eachCell({ includeEmpty: true }, (cell, col) => {
    headers[col] = cellText(cell);
  });

  const epcCol = headers.findIndex((h) => h && EPC_HEADERS.has(h.toLowerCase()));
  if (epcCol < 0) {
    throw new Error('No EPC column found. Name one column "EPC" and try again.');
  }

  const rows = new Map();
  let skipped = 0;
  for (let r = 2; r <= sheet.rowCount; r++) {
    const row = sheet.getRow(r);
    const epc = cellText(row.getCell(epcCol)).toUpperCase();
    if (!epc) {
      skipped++;
      continue;
    }
    const fields = [];
    headers.forEach((header, col) => {
      if (col === epcCol || !header) return;
      const value = cellText(row.getCell(col));
      if (value) fields.push({ l: header, v: value });
    });
    // A later row wins, so a corrected duplicate is the one kept.
    rows.set(epc, fields);
  }
  return { rows, skipped, headers: headers.filter(Boolean) };
}

async function uploadCmd(args, { auth, db }) {
  const companyId = await companyIdOf(auth, db, args.company);
  const { rows, skipped, headers } = await readSheet(args.file);
  if (rows.size === 0) throw new Error("No rows with an EPC found.");

  const [firstEpc, firstFields] = rows.entries().next().value;
  console.log(`Company:  ${companyId}`);
  console.log(`Columns:  ${headers.join(", ")}`);
  console.log(`Products: ${rows.size}${skipped ? ` (${skipped} row(s) skipped: no EPC)` : ""}`);
  console.log(`\nFirst row, as the phone will show it:`);
  console.log(`  tag ${firstEpc}`);
  firstFields.forEach((f) => console.log(`  ${f.l.padEnd(22)} ${f.v}`));

  if (!args.yes && !(await confirm(`\nUpload ${rows.size} products?`))) {
    console.log("Nothing uploaded.");
    return;
  }

  const collection = db.collection("companies").doc(companyId).collection(COLLECTION);
  let written = 0;
  const entries = [...rows.entries()];
  for (let i = 0; i < entries.length; i += 400) {
    const batch = db.batch();
    for (const [epc, fields] of entries.slice(i, i + 400)) {
      batch.set(collection.doc(epc), { epc, fields, updatedAt: FieldValue.serverTimestamp() });
    }
    await batch.commit();
    written += Math.min(400, entries.length - i);
    process.stdout.write(`\r  uploaded ${written}/${entries.length}`);
  }
  console.log(`\nDone. ${written} products are live; the app shows them on the next scan.`);
}

async function checkCmd(args, { auth, db }) {
  const companyId = await companyIdOf(auth, db, args.company);
  const collection = db.collection("companies").doc(companyId).collection(COLLECTION);
  const count = (await collection.count().get()).data().count;
  console.log(`${count} products loaded for ${companyId}\n`);
  const sample = await collection.limit(3).get();
  sample.docs.forEach((doc) => {
    const data = doc.data();
    const summary = (data.fields || []).slice(0, 3).map((f) => `${f.l}=${f.v}`).join("  ");
    console.log(`  ${doc.id}  ${summary}`);
  });
}

async function clearCmd(args, { auth, db }) {
  const companyId = await companyIdOf(auth, db, args.company);
  const collection = db.collection("companies").doc(companyId).collection(COLLECTION);
  const count = (await collection.count().get()).data().count;
  if (count === 0) {
    console.log("Nothing to clear.");
    return;
  }
  if (!args.yes && !(await confirm(`Delete all ${count} products for ${companyId}?`))) {
    console.log("Left alone.");
    return;
  }
  let removed = 0;
  for (;;) {
    const page = await collection.limit(400).get();
    if (page.empty) break;
    const batch = db.batch();
    page.docs.forEach((doc) => batch.delete(doc.ref));
    await batch.commit();
    removed += page.size;
    process.stdout.write(`\r  deleted ${removed}/${count}`);
  }
  console.log(`\nDone. ${removed} products removed.`);
}

async function main() {
  const args = parseArgs(process.argv.slice(2));
  if (!args.company) throw new Error("--company is required (owner's email or company id)");
  const project = open(args);
  console.log(`Project: ${project.projectId}\n`);

  if (args.check) return checkCmd(args, project);
  if (args.clear) return clearCmd(args, project);
  if (!args.file) throw new Error("--file is required (the .xlsx to upload), or use --check / --clear");
  return uploadCmd(args, project);
}

// Exported so the sheet reading can be checked without touching Firebase.
module.exports = { main, readSheet, cellText };

if (require.main === module) {
  main().catch((e) => {
    console.error(`\n${e.message}`);
    process.exit(1);
  });
}
