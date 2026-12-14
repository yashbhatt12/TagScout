"use strict";

/**
 * Create products in bulk for testing, straight into a company's catalog.
 *
 *   node scripts/seedProducts.js --company tagscout88+r1jewel@gmail.com --locations
 *   node scripts/seedProducts.js --company tagscout88+r1jewel@gmail.com --count 10
 *   node scripts/seedProducts.js --company tagscout88+r1jewel@gmail.com --list
 *
 * Writes the same document shape as the create action in functions/src/products.ts
 * (sku, skuKey, trackingMode, isActive, timestamps) plus the sku_index entry, so
 * the app and the GRN importer find these products by SKU exactly as usual.
 *
 * --locations prints the company's warehouses, racks and bins: those names and
 * bin codes are what a GRN sheet's "Warehouse Name" and "Bin Code" must match.
 *
 * Options:
 *   --company <email|id>  Owner's login or the company id (required)
 *   --count <n>           How many products to create (default 10)
 *   --prefix <text>       SKU prefix (default R1-TEST)
 *   --start <n>           First serial number in the SKU (default 1)
 *   --type <type>         it_asset | non_it_asset | apparel | jewellery | food | general
 *                         (default: read from the company's own product types)
 *   --hsn <digits>        HSN code, 4/6/8 digits (default by type)
 *   --list                List the products already in the catalog, then stop
 *   --locations           List warehouses, racks and bins, then stop
 *   --dry                 Show what would be created, write nothing
 *   --yes                 Don't ask for confirmation
 *   --key <file>          Service account key (default C:\\Users\\Microsoft\\firebase-keys\\tagscout-in-admin.json)
 */

const fs = require("fs");
const readline = require("readline");
const { initializeApp, cert, getApps } = require("firebase-admin/app");
const { getAuth } = require("firebase-admin/auth");
const { getFirestore, Timestamp } = require("firebase-admin/firestore");

const FLAGS = new Set(["--yes", "--dry", "--list", "--locations"]);
const PRODUCT_TYPES = new Set(["it_asset", "non_it_asset", "apparel", "jewellery", "food", "general"]);
const DEFAULT_HSN = { jewellery: "711319", apparel: "610910", food: "210690", it_asset: "847130", non_it_asset: "940330", general: "392690" };
const UOM = { jewellery: "piece", apparel: "piece", food: "piece", it_asset: "piece", non_it_asset: "piece", general: "piece" };

function parseArgs(argv) {
  const args = { key: "C:\\Users\\Microsoft\\firebase-keys\\tagscout-in-admin.json", count: "10", prefix: "R1-TEST", start: "1" };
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
  if (!args.company) throw new Error("--company is required (owner's email or the company id)");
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

const skuKeyOf = (sku) => sku.trim().toLowerCase();

/** Java's URLEncoder.encode(value, "UTF-8"), which the app uses for document ids. */
function javaUrlEncode(value) {
  return encodeURIComponent(value)
    .replace(/%20/g, "+")
    .replace(/[!'()~]/g, (c) => "%" + c.charCodeAt(0).toString(16).toUpperCase());
}

const indexDocId = (skuKey) => "k_" + javaUrlEncode(skuKey);

/** The company's own product types, so the default matches how it was set up. */
async function companyTypes(company) {
  const snap = await company.collection("settings").doc("config").get();
  const types = snap.exists ? snap.get("productTypes") : null;
  return Array.isArray(types) ? types.filter((t) => PRODUCT_TYPES.has(t)) : [];
}

/** Product-level custom fields that the type marks required, filled with sane values. */
function customFieldsFor(type, n) {
  const pad = String(n).padStart(3, "0");
  if (type === "jewellery") return { designCode: `DSG-${pad}`, metal: "Gold", purity: "22K" };
  if (type === "apparel") return { styleCode: `STY-${pad}`, size: "M", colour: "Black" };
  if (type === "it_asset") return { manufacturer: "Test Co" };
  return {};
}

function productName(type, n) {
  const pad = String(n).padStart(3, "0");
  if (type === "jewellery") return `Test Ring ${pad}`;
  if (type === "apparel") return `Test Shirt ${pad}`;
  if (type === "food") return `Test Pack ${pad}`;
  return `Test Product ${pad}`;
}

async function listProducts(company) {
  const snap = await company.collection("products").get();
  if (snap.empty) {
    console.log("No products in the catalog.");
    return;
  }
  console.log(`${snap.size} product(s):`);
  snap.docs
    .map((d) => ({ sku: String(d.get("sku") || ""), title: String(d.get("title") || ""), type: String(d.get("productType") || "") }))
    .sort((a, b) => a.sku.localeCompare(b.sku))
    .forEach((p) => console.log(`  ${p.sku.padEnd(16)} ${p.type.padEnd(12)} ${p.title}`));
}

async function listLocations(company) {
  const warehouses = await company.collection("warehouses").get();
  if (warehouses.empty) {
    console.log("No warehouses/stores set up yet — a GRN import has nowhere to receive into.");
    return;
  }
  for (const wh of warehouses.docs) {
    console.log(`\nWarehouse Name: ${String(wh.get("name") || "")}`);
    const racks = await wh.ref.collection("racks").get();
    for (const rack of racks.docs) {
      console.log(`  Rack: ${String(rack.get("name") || rack.get("rackCode") || rack.id)}`);
      const bins = await rack.ref.collection("bins").get();
      if (bins.empty) console.log("    (no bins)");
      bins.docs.forEach((b) => console.log(`    Bin Code: ${String(b.get("binCode") || "")}`));
    }
  }
  console.log("\nUse these exact names in the GRN sheet's Warehouse Name and Bin Code columns.");
}

async function main() {
  const args = parseArgs(process.argv.slice(2));
  const { auth, db, projectId } = open(args);
  const companyId = await companyIdOf(auth, db, args.company);
  const company = db.collection("companies").doc(companyId);
  console.log(`Project ${projectId}, company ${companyId}`);

  if (args.list) return listProducts(company);
  if (args.locations) return listLocations(company);

  const types = await companyTypes(company);
  const type = args.type || types[0] || "general";
  if (!PRODUCT_TYPES.has(type)) throw new Error(`Unknown product type '${type}'`);
  if (types.length && !types.includes(type)) {
    console.log(`Note: this company's types are ${types.join(", ")} — creating '${type}' anyway.`);
  }

  const hsnCode = String(args.hsn || DEFAULT_HSN[type]).replace(/[\s.-]/g, "");
  if (![4, 6, 8].includes(hsnCode.length) || !/^[0-9]+$/.test(hsnCode)) {
    throw new Error("HSN code must be 4, 6 or 8 digits");
  }

  const count = Number(args.count);
  const start = Number(args.start);
  if (!Number.isInteger(count) || count < 1 || count > 500) throw new Error("--count must be 1 to 500");
  if (!Number.isInteger(start) || start < 1) throw new Error("--start must be 1 or more");

  const planned = [];
  for (let i = 0; i < count; i++) {
    const n = start + i;
    planned.push({ sku: `${args.prefix}-${String(n).padStart(3, "0")}`, n });
  }

  // Skip SKUs that already exist, so the script can be run again safely.
  const products = company.collection("products");
  const index = company.collection("sku_index");
  const fresh = [];
  for (const p of planned) {
    const key = skuKeyOf(p.sku);
    const taken = (await index.doc(indexDocId(key)).get()).exists ||
      !(await products.where("skuKey", "==", key).limit(1).get()).empty;
    if (taken) console.log(`  skip ${p.sku} (already in the catalog)`);
    else fresh.push({ ...p, key });
  }
  if (fresh.length === 0) {
    console.log("Nothing to create.");
    return;
  }

  console.log(`\nWill create ${fresh.length} ${type} product(s), HSN ${hsnCode}:`);
  fresh.forEach((p) => console.log(`  ${p.sku}  ${productName(type, p.n)}`));
  if (args.dry) return console.log("\n--dry: nothing written.");
  if (!args.yes && !(await confirm("\nCreate these products?"))) return console.log("Cancelled.");

  const now = Timestamp.now();
  let made = 0;
  for (const p of fresh) {
    const ref = products.doc();
    await db.runTransaction(async (txn) => {
      const indexRef = index.doc(indexDocId(p.key));
      if ((await txn.get(indexRef)).exists) throw new Error(`A product with SKU '${p.sku}' already exists`);
      txn.set(ref, {
        title: productName(type, p.n),
        hsnCode,
        shortName: p.sku,
        productType: type,
        categoryId: "",
        subCategoryId: "",
        brandId: "",
        description: "Created by seedProducts.js for testing",
        barcode: "",
        unitOfMeasure: UOM[type] || "piece",
        status: "active",
        customFields: customFieldsFor(type, p.n),
        imageUrl: "",
        sku: p.sku,
        skuKey: p.key,
        trackingMode: "unit",
        isActive: true,
        createdAt: now,
        createdBy: "script:seedProducts",
        updatedAt: now,
        updatedBy: "script:seedProducts",
      });
      txn.set(indexRef, { productId: ref.id, sku: p.sku });
    });
    made++;
  }
  console.log(`\nCreated ${made} product(s). Use these SKUs in the GRN sheet's SKU column.`);
}

main().catch((e) => {
  console.error(`\n${e.message}`);
  process.exit(1);
});
