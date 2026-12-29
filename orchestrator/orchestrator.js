#!/usr/bin/env node
import fs from 'fs';
import path from 'path';
import { fileURLToPath } from 'url';
const __dirname = path.dirname(fileURLToPath(import.meta.url));
const ROOT = path.resolve(__dirname, '..');
const cfg = JSON.parse(fs.readFileSync(path.join(ROOT, 'agents', 'agents.config.json'), 'utf8'));
const cmd = process.argv[2] || 'status';
if (cmd === 'status') { console.log(cfg.system); console.log(cfg.hierarchy.pattern); process.exit(0); }
let ok = true;
for (const [slug, a] of Object.entries(cfg.agents)) {
  for (const art of a.artifacts) {
    const exists = fs.existsSync(path.join(ROOT, art));
    console.log(`[${exists ? 'PASS' : 'FAIL'}] ${slug}: ${art}`);
    if (!exists) ok = false;
  }
}
process.exit(ok ? 0 : 1);
