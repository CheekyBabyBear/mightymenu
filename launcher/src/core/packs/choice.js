'use strict';
/** Manual Minecraft version / loader choices for packs that don't declare them. */
const VERSION_RE = /^[0-9A-Za-z][0-9A-Za-z._ -]{0,31}$/;
const LOADERS = ['vanilla', 'fabric', 'quilt', 'neoforge'];
const MISSING_VERSION = /minecraft version|No Minecraft version/i;
const MISSING_LOADER = /loader\.type must be/i;

/**
 * Manual choices for a pack whose Minecraft version (or loader) could not be read.
 * They only fill gaps: a version the pack declares always wins.
 */
function checkChoice(choice = {}) {
  const out = {};
  if (choice.mcVersion != null && choice.mcVersion !== '') {
    if (typeof choice.mcVersion !== 'string' || !VERSION_RE.test(choice.mcVersion)) throw new Error('Invalid Minecraft version');
    out.mcVersion = choice.mcVersion;
  }
  if (choice.loader != null && choice.loader !== '') {
    if (!LOADERS.includes(choice.loader)) throw new Error(`Unsupported loader ${choice.loader}`);
    out.loader = choice.loader;
  }
  return out;
}

/** Drops the "version missing" problems that a manual choice answers. */
function withoutAnswered(problems, choice) {
  return problems.filter((p) => !(choice.mcVersion && MISSING_VERSION.test(p)) && !(choice.loader && MISSING_LOADER.test(p)));
}

module.exports = { checkChoice, withoutAnswered, LOADERS };
