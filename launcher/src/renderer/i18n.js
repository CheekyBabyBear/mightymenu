'use strict';
/* Launcher UI translations. Elements with data-i18n="key" get their text replaced. Missing keys fall back to English. */
window.I18N = {
  en: {
    'nav.home': 'Home', 'nav.accounts': 'Accounts', 'nav.versions': 'Versions', 'nav.mods': 'Mods', 'nav.modpacks': 'Modpacks',
    'nav.launch': 'Launch options', 'nav.performance': 'Performance', 'nav.news': 'News', 'nav.settings': 'Settings',
    'home.mode': 'MODE', 'home.installation': 'Installation', 'home.memory': 'Memory', 'home.launch': 'LAUNCH',
    'home.news': 'News & announcements', 'home.status': 'Status', 'home.changelog': 'Latest changelog', 'home.log': 'Game log',
    'common.cancel': 'Cancel', 'common.all': 'See all', 'common.save': 'Save', 'common.openLogs': 'Open logs',
    'welcome.morning': 'Good morning', 'welcome.afternoon': 'Good afternoon', 'welcome.evening': 'Good evening', 'welcome.xmas': 'Merry Christmas',
  },
  es: {
    'nav.home': 'Inicio', 'nav.accounts': 'Cuentas', 'nav.versions': 'Versiones', 'nav.mods': 'Mods', 'nav.modpacks': 'Modpacks',
    'nav.launch': 'Opciones de inicio', 'nav.performance': 'Rendimiento', 'nav.news': 'Noticias', 'nav.settings': 'Ajustes',
    'home.mode': 'MODO', 'home.installation': 'Instalación', 'home.memory': 'Memoria', 'home.launch': 'JUGAR',
    'home.news': 'Noticias y anuncios', 'home.status': 'Estado', 'home.changelog': 'Últimos cambios', 'home.log': 'Registro del juego',
    'common.cancel': 'Cancelar', 'common.all': 'Ver todo', 'common.save': 'Guardar', 'common.openLogs': 'Abrir registros',
    'welcome.morning': 'Buenos días', 'welcome.afternoon': 'Buenas tardes', 'welcome.evening': 'Buenas noches', 'welcome.xmas': 'Feliz Navidad',
  },
  de: {
    'nav.home': 'Start', 'nav.accounts': 'Konten', 'nav.versions': 'Versionen', 'nav.mods': 'Mods', 'nav.modpacks': 'Modpacks',
    'nav.launch': 'Startoptionen', 'nav.performance': 'Leistung', 'nav.news': 'Neuigkeiten', 'nav.settings': 'Einstellungen',
    'home.mode': 'MODUS', 'home.installation': 'Installation', 'home.memory': 'Speicher', 'home.launch': 'STARTEN',
    'home.news': 'Neuigkeiten', 'home.status': 'Status', 'home.changelog': 'Letzte Änderungen', 'home.log': 'Spielprotokoll',
    'common.cancel': 'Abbrechen', 'common.all': 'Alle', 'common.save': 'Speichern', 'common.openLogs': 'Protokolle öffnen',
    'welcome.morning': 'Guten Morgen', 'welcome.afternoon': 'Guten Tag', 'welcome.evening': 'Guten Abend', 'welcome.xmas': 'Frohe Weihnachten',
  },
};
window.t = (key, lang) => {
  const l = lang || window.__lang || 'en';
  return (window.I18N[l] && window.I18N[l][key]) || window.I18N.en[key] || key;
};
window.applyI18n = (lang) => {
  window.__lang = lang;
  document.documentElement.lang = lang;
  document.querySelectorAll('[data-i18n]').forEach((e) => { e.textContent = window.t(e.dataset.i18n, lang); });
};
