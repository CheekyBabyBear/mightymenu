'use strict';
/**
 * Turns low-level errors into messages a player can act on. The raw error still goes to the
 * log file; the UI shows { title, message, hint } plus an "Open logs" button.
 */
const RULES = [
  [/cancelled/i, 'Cancelled', 'The download was cancelled.', 'Start it again whenever you like; finished files are kept.'],
  [/ENOTFOUND|EAI_AGAIN|ECONNREFUSED|ECONNRESET|ETIMEDOUT|fetch failed|network|socket hang up/i, 'No connection', 'The launcher could not reach the internet.', 'Check your connection or firewall and try again.'],
  [/Integrity check failed|checksum|sha(1|256|512) mismatch/i, 'Corrupted download', 'A downloaded file did not match its checksum and was deleted.', 'Try again. If it keeps happening, your connection or antivirus may be altering files.'],
  [/ENOSPC|not enough disk space|Insufficient disk/i, 'Not enough disk space', 'The drive is full.', 'Free some space or change the download location in Settings.'],
  [/EACCES|EPERM/i, 'Permission denied', 'Windows blocked access to a file.', 'Close the game and any program using the folder, then try again.'],
  [/No Microsoft client ID/i, 'Microsoft sign-in not set up', 'This build has no approved Microsoft app ID.', 'Add one in Settings > Account, or use an offline name for singleplayer.'],
  [/session expired|sign in again/i, 'Session expired', 'Your Microsoft sign-in has expired.', 'Open Accounts and sign in again.'],
  [/does not own Minecraft/i, 'No Minecraft licence', 'This Microsoft account does not own Minecraft: Java Edition.', 'Sign in with the account that bought the game.'],
  [/Xbox/i, 'Xbox sign-in problem', null, 'Follow the message above, then sign in again.'],
  [/Java .*(not found|missing)|ENOENT.*java|spawn .*java/i, 'Java not found', 'The Java runtime could not be started.', 'Clear the custom Java path in Launch settings to use the managed Java.'],
  [/need \d+|Unsupported Java|UnsupportedClassVersion/i, 'Wrong Java version', 'This Minecraft version needs a newer Java.', 'Clear the custom Java path so the launcher picks the right one.'],
  [/already running/i, 'Game already running', 'Minecraft is already open from this launcher.', null],
  [/Choose an instance|No instance/i, 'No installation selected', 'Pick or create an installation first.', 'Open Versions to create one.'],
  [/Add an account|No account/i, 'No account', 'Add an account before launching.', 'Open Accounts.'],
  [/conflict|breaks/i, 'Mod conflict', null, 'Open Mods to see which mods clash and disable one of them.'],
  [/HTTP 404/i, 'Not found', 'A file the launcher needs is missing on the server.', 'Try again later or pick another version.'],
];

function friendly(err) {
  const raw = String((err && err.message) || err || 'Unknown error');
  for (const [re, title, message, hint] of RULES) {
    if (re.test(raw)) return { title, message: message || raw, hint: hint || null, raw };
  }
  return { title: 'Something went wrong', message: raw.length > 240 ? `${raw.slice(0, 240)}...` : raw, hint: 'Open the logs for details.', raw };
}

module.exports = { friendly };
