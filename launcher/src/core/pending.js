'use strict';
/**
 * Applies mod changes that the in-game Nexus Mod Manager queued while the game was running.
 * Jars cannot be renamed or deleted while Minecraft has them open (Windows locks them), so the
 * game writes <instance>/nexus/pending-mods.json and the launcher applies it before the next start.
 *
 * Format: { "format": 1, "ops": [ { "op": "disable" | "enable" | "remove", "file": "x.jar" } ] }
 * Removed jars are moved to mods/.nexus-removed/ (recoverable), never deleted.
 */
const fs = require('fs');
const path = require('path');
const paths = require('./paths');
const log = require('./logger').scoped('pending');

const NAME_RE = /^[^/\\]+\.jar(\.disabled)?$/;

function apply(gameDir) {
  const file = path.join(gameDir, 'nexus', 'pending-mods.json');
  if (!fs.existsSync(file)) return { applied: 0, errors: [] };
  let data;
  try { data = JSON.parse(fs.readFileSync(file, 'utf8')); } catch (e) { return { applied: 0, errors: [`Bad pending file: ${e.message}`] }; }
  const modsDir = path.join(gameDir, 'mods');
  const errors = [];
  let applied = 0;
  for (const op of Array.isArray(data.ops) ? data.ops : []) {
    try {
      if (typeof op.file !== 'string' || !NAME_RE.test(op.file)) throw new Error(`Refusing file name ${JSON.stringify(op.file)}`);
      const src = paths.safeJoin(modsDir, op.file);
      if (!fs.existsSync(src)) throw new Error(`${op.file} no longer exists`);
      if (op.op === 'disable') {
        if (!op.file.endsWith('.disabled')) fs.renameSync(src, `${src}.disabled`);
      } else if (op.op === 'enable') {
        if (op.file.endsWith('.disabled')) fs.renameSync(src, src.slice(0, -'.disabled'.length));
      } else if (op.op === 'remove') {
        const trash = paths.ensureDir(path.join(modsDir, '.nexus-removed'));
        fs.renameSync(src, path.join(trash, op.file));
      } else {
        throw new Error(`Unknown op ${op.op}`);
      }
      applied++;
    } catch (e) {
      errors.push(e.message);
    }
  }
  fs.rmSync(file);
  if (applied || errors.length) log.info(`Applied ${applied} pending mod change(s)${errors.length ? `, ${errors.length} skipped: ${errors.join('; ')}` : ''}`);
  return { applied, errors };
}

module.exports = { apply };
