'use strict';
/** Evaluates Mojang-style "rules" arrays (used by libraries and arguments). */
const os = require('os');

function osName() {
  return process.platform === 'win32' ? 'windows' : process.platform === 'darwin' ? 'osx' : 'linux';
}
function archName() { return process.arch === 'x64' ? 'x86_64' : process.arch === 'arm64' ? 'arm64' : process.arch === 'ia32' ? 'x86' : process.arch; }

function ruleMatches(rule, features) {
  if (rule.os) {
    if (rule.os.name && rule.os.name !== osName()) return false;
    if (rule.os.arch && !(rule.os.arch === 'x86' ? process.arch === 'ia32' : rule.os.arch === archName())) return false;
    if (rule.os.version) {
      try { if (!new RegExp(rule.os.version).test(os.release())) return false; } catch { return false; }
    }
  }
  if (rule.features) {
    for (const [k, v] of Object.entries(rule.features)) if (Boolean(features[k]) !== v) return false;
  }
  return true;
}

/** No rules => allowed. Otherwise the last matching rule decides; default disallow. */
function allowed(rules, features = {}) {
  if (!rules || rules.length === 0) return true;
  let result = false;
  for (const r of rules) if (ruleMatches(r, features)) result = r.action === 'allow';
  return result;
}

module.exports = { allowed, osName, archName };
