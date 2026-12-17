"use strict";

/**
 * Exhibition demo data: the six products on the tagged boxes, their photos,
 * and the thirty tags enrolled into the bins each demo needs.
 *
 *   node scripts/seedExpoDemo.js --company tagscout88+r1warehouse@gmail.com \
 *        --file "C:\\path\\EXPO_DEMO_PRODUCT_RFID.xlsx" --plan
 *   node scripts/seedExpoDemo.js --company ... --file "..." --images "C:\\path\\photos"
 *   node scripts/seedExpoDemo.js --company ... --file "..." --picklist "C:\\path\\EXPO_PickList.xlsx"
 *
 * The sheet needs the columns CODE, PRODUCT, RFID TAGID and USE CASE; one row
 * per tagged box. Each CODE becomes one product (SKU "EXPO-<CODE>").
 *
 * Where the units land:
 *   Stock Take        a new bin of its own, created under the chosen warehouse
 *                     so it's obvious on the Cycle Count screen
 *   Pick List         spread over the warehouse's existing bins, round robin
 *   In/Out Warehouse  the same existing bins, carrying on round robin
 *
 * Photos are optional: put one image per CODE in the --images folder, named
 * HD.jpg, RAM.png and so on. Each is uploaded to
 * companies/{id}/products/{productId}/ and set as the product's photo.
 *
 * Everything goes through the same server code the app uses (locationsV1,
 * productsV1, enrollUnitsV1), so the rules are identical. Safe to re-run:
 * products, the bin and already-enrolled tags are skipped.
 * Uses the built functions code: run `npm run build` in functions/ first.
 *
 * Options:
 *   --company <email|id>   the demo company (required)
 *   --file <xlsx>          the tag sheet (required)
 *   --warehouse <text>     which warehouse to use; matched on the name,
 *                          case-insensitive, partial (default "Andheri")
 *   --bin <code>           bin code for the Stock Take boxes (default EXPO-STOCK)
 *   --rack <name>          rack to hold that bin, created if missing (default EXPO)
 *   --images <folder>      product photos named <CODE>.jpg / .png / .jpeg / .webp
 *   --picklist <xlsx>      also write the Pick List file for the 10 Pick List tags
 *   --bucket <name>        storage bucket (default tagscout-in.firebasestorage.app)
 *   --plan                 show what would happen, write nothing
 *   --yes                  don't ask for confirmation
 *   --key <file>           service account key
 */

const fs = require("fs");
const path = require("path");
const readline = require("readline");
const crypto = require("crypto");

const FLAGS = new Set(["--plan", "--yes"]);
const EPC_RULE = "hex, 16-124 characters in groups of 4";

// 8-digit HSN per product code; edit a product in the app if a code is wrong.
const HSN = {
  HD: "84717020",   // storage units
  RAM: "84733030",  // parts of computers
  MB: "84733030",
  KB: "84716060",   // input units
  TB: "84713010",   // portable computers
  TPH: "84439959",  // printer parts
};
const DEFAULT_HSN = "84733030";
const IMAGE_EXTENSIONS = [".jpg", ".jpeg", ".png", ".webp"];
const CONTENT_TYPE = {".jpg": "image/jpeg", ".jpeg": "image/jpeg", ".png": "image/png", ".webp": "image/webp"};
const MAX_IMAGE_BYTES = 2 * 1024 * 1024;

const STOCK_TAKE = "stock take";
const PICK_LIST = "pick list";
const IN_OUT = "in/out warehouse";

function parseArgs(argv) {
  const args = {
    key: "C:\\Users\\Microsoft\\firebase-keys\\tagscout-in-admin.json",
    warehouse: "Andheri", bin: "EXPO-STOCK", rack: "EXPO",
    bucket: "tagscout-in.firebasestorage.app",
  };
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
  if (!args.company) throw new Error("--company is required");
  if (!args.file) throw new Error("--file is required (the tag sheet)");
  return args;
}

async function confirm(question) {
  const rl = readline.createInterface({input: process.stdin, output: process.stdout});
  const answer = await new Promise((done) => rl.question(`${question} [y/N] `, done));
  rl.close();
  return answer.trim().toLowerCase() === "y";
}

const cellText = (v) => {
  if (v === null || v === undefined) return "";
  if (typeof v === "object") {
    if (v.text) return String(v.text).trim();
    if (v.result !== undefined) return String(v.result).trim();
    if (Array.isArray(v.richText)) return v.richText.map((t) => t.text).join("").trim();
    return "";
  }
  return String(v).trim();
};

const isValidEpc = (epc) => epc.length >= 16 && epc.length <= 124 && epc.length % 4 === 0 && /^[0-9A-F]+$/.test(epc);

/** Reads the tag sheet into rows, and fails loudly on anything the server would reject. */
async function readSheet(ExcelJS, file) {
  if (!fs.existsSync(file)) throw new Error(`File not found: ${file}`);
  const workbook = new ExcelJS.Workbook();
  await workbook.xlsx.readFile(file);
  const sheet = workbook.worksheets[0];
  if (!sheet) throw new Error("The workbook has no sheets.");

  const headers = [];
  sheet.getRow(1).eachCell({includeEmpty: true}, (cell, col) => {
    headers[col] = cellText(cell.value).toLowerCase();
  });
  const col = (...names) => {
    const i = headers.findIndex((h) => h && names.includes(h));
    if (i < 0) throw new Error(`The sheet needs a '${names[0].toUpperCase()}' column`);
    return i;
  };
  const codeCol = col("code");
  const productCol = col("product");
  const epcCol = col("rfid tagid", "epc", "epc code", "tag id");
  const useCol = col("use case");

  const rows = [];
  const seen = new Map();
  const problems = [];
  sheet.eachRow({includeEmpty: false}, (row, n) => {
    if (n === 1) return;
    const code = cellText(row.getCell(codeCol).value).toUpperCase();
    const product = cellText(row.getCell(productCol).value);
    const epc = cellText(row.getCell(epcCol).value).toUpperCase();
    const useCase = cellText(row.getCell(useCol).value).toLowerCase();
    if (!code && !product && !epc) return;
    if (!code || !product || !epc) problems.push(`row ${n}: CODE, PRODUCT and RFID TAGID are all needed`);
    else if (!isValidEpc(epc)) problems.push(`row ${n}: '${epc}' isn't a valid tag ID (${EPC_RULE})`);
    else if (seen.has(epc)) problems.push(`row ${n}: tag ${epc} also appears on row ${seen.get(epc)}`);
    else {
      seen.set(epc, n);
      if (![STOCK_TAKE, PICK_LIST, IN_OUT].includes(useCase)) {
        problems.push(`row ${n}: USE CASE '${useCase}' isn't one of Stock Take, Pick List, In/Out Warehouse`);
      } else rows.push({rowNumber: n, code, product, epc, useCase});
    }
  });
  if (problems.length) throw new Error(`The sheet has problems:\n  ${problems.join("\n  ")}`);
  if (!rows.length) throw new Error("No usable rows found.");
  return rows;
}

/** Accepts the owner's email or the company id, like the other scripts do. */
async function companyIdOf(getAuth, db, readMemberClaims, companyArg) {
  if (!companyArg.includes("@")) {
    const doc = await db.collection("companies").doc(companyArg).get();
    if (!doc.exists) throw new Error(`No company with id ${companyArg}`);
    return companyArg;
  }
  const user = await getAuth().getUserByEmail(companyArg.trim().toLowerCase()).catch(() => null);
  const claims = user && readMemberClaims(user.customClaims);
  if (!claims) throw new Error(`No login for ${companyArg}`);
  return claims.companyId;
}

/** Every bin of one warehouse, in a stable order. */
async function binsOf(db, companyId, warehouseId) {
  const warehouse = db.collection("companies").doc(companyId).collection("warehouses").doc(warehouseId);
  const out = [];
  const racks = (await warehouse.collection("racks").get()).docs
    .sort((a, b) => String(a.get("name") ?? "").localeCompare(String(b.get("name") ?? "")));
  for (const rack of racks) {
    const bins = (await rack.ref.collection("bins").get()).docs
      .sort((a, b) => String(a.get("binCode") ?? "").localeCompare(String(b.get("binCode") ?? "")));
    for (const b of bins) {
      out.push({
        binId: b.id,
        binCode: String(b.get("binCode") ?? ""),
        rackId: rack.id,
        rackName: String(rack.get("name") ?? ""),
        warehouseId,
      });
    }
  }
  return out;
}

/** Uploads one photo and returns a URL the app can load. */
async function uploadPhoto(bucket, companyId, productId, file) {
  const ext = path.extname(file).toLowerCase();
  const bytes = fs.statSync(file).size;
  if (bytes > MAX_IMAGE_BYTES) {
    throw new Error(`${path.basename(file)} is ${(bytes / 1024 / 1024).toFixed(1)} MB; the app's limit is 2 MB`);
  }
  const destination = `companies/${companyId}/products/${productId}/${Date.now()}${ext}`;
  const token = crypto.randomUUID();
  await bucket.upload(file, {
    destination,
    metadata: {
      contentType: CONTENT_TYPE[ext] || "image/jpeg",
      metadata: {firebaseStorageDownloadTokens: token},
    },
  });
  return `https://firebasestorage.googleapis.com/v0/b/${bucket.name}/o/${encodeURIComponent(destination)}?alt=media&token=${token}`;
}

function photoFor(folder, code) {
  if (!folder) return null;
  for (const ext of IMAGE_EXTENSIONS) {
    const file = path.join(folder, code + ext);
    if (fs.existsSync(file)) return file;
    const lower = path.join(folder, code.toLowerCase() + ext);
    if (fs.existsSync(lower)) return lower;
  }
  return null;
}

async function writePickList(ExcelJS, file, items) {
  const workbook = new ExcelJS.Workbook();
  const sheet = workbook.addWorksheet("Pick List");
  sheet.addRow(["Product Name", "Product ID", "EPC Code", "Bin Number", "Order ID"]);
  for (const item of items) sheet.addRow([item.product, item.sku, item.epc, item.binCode, item.orderId]);
  [34, 14, 28, 14, 14].forEach((w, i) => {
    sheet.columns[i].width = w;
  });
  await workbook.xlsx.writeFile(file);
}

async function main() {
  const args = parseArgs(process.argv.slice(2));
  if (!fs.existsSync(args.key)) throw new Error(`Key not found: ${args.key}`);
  const key = JSON.parse(fs.readFileSync(args.key, "utf8"));
  // The server code starts Firebase itself from these, with the admin key.
  process.env.GOOGLE_APPLICATION_CREDENTIALS = path.resolve(args.key);
  process.env.GCLOUD_PROJECT = key.project_id;

  const ExcelJS = require("exceljs");
  const {getAuth} = require("firebase-admin/auth");
  const {getFirestore} = require("firebase-admin/firestore");
  const {getStorage} = require("firebase-admin/storage");
  const lib = {
    location: require("../lib/locations").runLocationAction,
    product: require("../lib/products").runProductAction,
    enroll: require("../lib/enroll").enrollUnits,
  };
  const {readMemberClaims} = require("../lib/members");
  const db = getFirestore();
  const actor = "sna-expo-seed";

  const rows = await readSheet(ExcelJS, args.file);
  const companyId = await companyIdOf(getAuth, db, readMemberClaims, args.company);
  const company = db.collection("companies").doc(companyId);
  console.log(`Project ${key.project_id}, company ${companyId}`);
  console.log(`${rows.length} tags on ${new Set(rows.map((r) => r.code)).size} products`);

  // ── The warehouse and its bins ───────────────────────────────────
  const warehouses = (await company.collection("warehouses").get()).docs
    .map((d) => ({id: d.id, name: String(d.get("name") ?? "")}));
  if (!warehouses.length) throw new Error("This company has no warehouses yet — set one up first.");
  const wanted = args.warehouse.trim().toLowerCase();
  const matches = warehouses.filter((w) => w.name.toLowerCase().includes(wanted));
  if (matches.length !== 1) {
    const names = warehouses.map((w) => `'${w.name}'`).join(", ");
    throw new Error(matches.length
      ? `'${args.warehouse}' matches more than one warehouse: ${names}. Use --warehouse with the full name.`
      : `No warehouse matching '${args.warehouse}'. This company has: ${names}`);
  }
  const warehouse = matches[0];
  const existing = await binsOf(db, companyId, warehouse.id);
  const reusable = existing.filter((b) => b.binCode.toUpperCase() !== args.bin.toUpperCase());
  if (reusable.length < 2) {
    throw new Error(`'${warehouse.name}' needs at least two existing bins for the Pick List and In/Out boxes; it has ${reusable.length}.`);
  }

  // ── Who goes where ───────────────────────────────────────────────
  const byUse = {
    [STOCK_TAKE]: rows.filter((r) => r.useCase === STOCK_TAKE),
    [PICK_LIST]: rows.filter((r) => r.useCase === PICK_LIST),
    [IN_OUT]: rows.filter((r) => r.useCase === IN_OUT),
  };
  const plan = [];
  byUse[STOCK_TAKE].forEach((r) => plan.push({...r, bin: null})); // the new bin, made below
  let turn = 0;
  for (const r of [...byUse[PICK_LIST], ...byUse[IN_OUT]]) {
    plan.push({...r, bin: reusable[turn % reusable.length]});
    turn++;
  }

  console.log(`\nWarehouse: ${warehouse.name}`);
  console.log(`  Stock Take       ${byUse[STOCK_TAKE].length} tags  → new bin ${args.bin} (rack ${args.rack})`);
  console.log(`  Pick List        ${byUse[PICK_LIST].length} tags  → existing bins`);
  console.log(`  In/Out Warehouse ${byUse[IN_OUT].length} tags  → existing bins`);
  const codes = [...new Set(rows.map((r) => r.code))];
  console.log(`\nProducts: ${codes.map((c) => `EXPO-${c}`).join(", ")}`);
  for (const code of codes) {
    const photo = photoFor(args.images, code);
    if (args.images && !photo) console.log(`  no photo found for ${code} in ${args.images}`);
  }
  if (args.plan) {
    console.log("\n--plan: nothing written.");
    for (const p of plan) console.log(`  ${p.epc}  ${p.code.padEnd(4)} ${p.useCase.padEnd(17)} ${p.bin ? p.bin.binCode : args.bin}`);
    return;
  }
  if (!args.yes && !(await confirm("\nWrite this to the demo company?"))) return console.log("Cancelled.");

  // ── Products ─────────────────────────────────────────────────────
  const bucket = args.images ? getStorage().bucket(args.bucket) : null;
  const products = new Map(); // code → { id, sku, title }
  for (const code of codes) {
    const sku = `EXPO-${code}`;
    const title = rows.find((r) => r.code === code).product;
    const found = (await company.collection("products").where("skuKey", "==", sku.toLowerCase()).limit(1).get()).docs[0];
    let productId;
    if (found) {
      productId = found.id;
      console.log(`  ${sku} already in the catalog`);
    } else {
      const made = await lib.product(db, companyId, actor, {
        action: "create",
        product: {
          sku, title, hsnCode: HSN[code] || DEFAULT_HSN, shortName: sku,
          productType: "general", unitOfMeasure: "piece", status: "active",
          description: "Exhibition demo stock", customFields: {},
        },
      });
      productId = made.id;
      console.log(`  ${sku} created — ${title}`);
    }
    products.set(code, {id: productId, sku, title});

    const photo = photoFor(args.images, code);
    if (photo && bucket) {
      const url = await uploadPhoto(bucket, companyId, productId, photo);
      await lib.product(db, companyId, actor, {action: "setImage", productId, imageUrl: url});
      console.log(`    photo set from ${path.basename(photo)}`);
    }
  }

  // ── The Stock Take bin ───────────────────────────────────────────
  let stockBin = existing.find((b) => b.binCode.toUpperCase() === args.bin.toUpperCase());
  if (stockBin) {
    console.log(`  bin ${args.bin} already exists`);
  } else {
    const racks = (await company.collection("warehouses").doc(warehouse.id).collection("racks").get()).docs;
    const sameName = racks.find((d) => String(d.get("name") ?? "").toLowerCase() === args.rack.toLowerCase());
    const rackId = sameName ? sameName.id
      : (await lib.location(db, companyId, {action: "createRack", warehouseId: warehouse.id, name: args.rack})).id;
    const made = await lib.location(db, companyId, {
      action: "createBin", warehouseId: warehouse.id, rackId,
      binCode: args.bin, name: "Exhibition demo — stock take",
    });
    stockBin = {binId: made.id, binCode: args.bin, rackId, rackName: args.rack, warehouseId: warehouse.id};
    console.log(`  bin ${args.bin} created under rack ${args.rack}`);
  }
  plan.filter((p) => p.bin === null).forEach((p) => {
    p.bin = stockBin;
  });

  // ── Enrol, one call per product and bin ──────────────────────────
  const groups = new Map();
  for (const p of plan) {
    const k = `${p.code}|${p.bin.binId}`;
    if (!groups.has(k)) groups.set(k, {code: p.code, bin: p.bin, epcs: []});
    groups.get(k).epcs.push(p.epc);
  }
  let enrolled = 0; let already = 0; let failed = 0;
  for (const g of groups.values()) {
    const product = products.get(g.code);
    const summary = await lib.enroll(db, companyId, actor, {
      productId: product.id,
      warehouseId: g.bin.warehouseId, rackId: g.bin.rackId, binId: g.bin.binId,
      batchId: "", referenceType: "enrollment", referenceId: "EXPO-DEMO",
      notes: "Exhibition demo",
      units: g.epcs.map((epc) => ({epc})),
    });
    for (const res of summary.results) {
      if (res.outcome === "ENROLLED") enrolled++;
      else if (res.outcome === "ALREADY_ENROLLED") already++;
      else {
        failed++;
        console.log(`    ${res.epc}: ${res.message || res.outcome}`);
      }
    }
    console.log(`  ${product.sku} → ${g.bin.binCode}: ${g.epcs.length} tag(s)`);
  }
  console.log(`\nEnrolled ${enrolled}, already there ${already}, failed ${failed}`);

  // ── The Pick List file ───────────────────────────────────────────
  if (args.picklist) {
    const items = plan.filter((p) => p.useCase === PICK_LIST).map((p) => ({
      product: p.product, sku: products.get(p.code).sku, epc: p.epc, binCode: p.bin.binCode, orderId: "EXPO-ORDER-01",
    }));
    await writePickList(ExcelJS, args.picklist, items);
    console.log(`Pick List written: ${args.picklist} (${items.length} rows, order EXPO-ORDER-01)`);
  }

  console.log("\nWhere everything is:");
  for (const p of plan.sort((a, b) => a.rowNumber - b.rowNumber)) {
    console.log(`  ${p.epc.padEnd(26)} ${products.get(p.code).sku.padEnd(9)} ${p.useCase.padEnd(17)} ${p.bin.binCode}`);
  }
}

main().catch((e) => {
  console.error(`\n${e.message}`);
  process.exit(1);
});
