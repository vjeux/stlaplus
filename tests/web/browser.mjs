// node tests/web/browser.mjs DRIVER BROWSER PAGE DIRECTORY: opens the website and its checker in a real browser and checks three specifications there.
// DRIVER is the address of the browser's WebDriver, for example http://127.0.0.1:4444. BROWSER is safari, iphone (Safari in the simulator), firefox, chrome or MicrosoftEdge. Pictures go into DIRECTORY.
import { mkdirSync, writeFileSync } from 'node:fs';

const [driver, browser, page, directory] = process.argv.slice(2);
const OPTIONS = {
  safari: { browserName: 'safari' },
  iphone: { browserName: 'safari', platformName: 'iOS', 'safari:useSimulator': true, ...(process.env.DEVICE && { 'safari:deviceUDID': process.env.DEVICE }) },
  firefox: { browserName: 'firefox', 'moz:firefoxOptions': { args: ['-headless'] } },
  chrome: { browserName: 'chrome', 'goog:chromeOptions': { args: ['--headless=new', '--window-size=1280,1000'] } },
  MicrosoftEdge: { browserName: 'MicrosoftEdge', 'ms:edgeOptions': { args: ['--headless=new', '--window-size=1280,1000'] } },
};
const nap = ms => new Promise(r => setTimeout(r, ms));
async function call(method, path, body) {
  const r = await fetch(driver + path, { method, headers: { 'content-type': 'application/json' }, body: body && JSON.stringify(body) }), { value } = await r.json();
  if (value?.error) throw new Error(`${path}: ${value.error}: ${value.message}`);
  return value;
}

let bad = 0;
function say(right, text) { console.log((right ? 'right: ' : 'WRONG: ') + text); if (!right) bad++; }

const { sessionId, capabilities } = await call('POST', '/session', { capabilities: { alwaysMatch: OPTIONS[browser] } }), at = '/session/' + sessionId;
const js = (script, ...args) => call('POST', at + '/execute/sync', { script, args });
const picture = async name => writeFileSync(`${directory}/${browser}-${name}.png`, Buffer.from(await call('GET', at + '/screenshot'), 'base64'));
console.log(`${capabilities.browserName} ${capabilities.browserVersion}, ${capabilities.platformName}`);
mkdirSync(directory, { recursive: true });
try {
  if (browser !== 'iphone') await call('POST', at + '/window/rect', { width: 1280, height: 1000 }).catch(() => { });
  await call('POST', at + '/url', { url: page }); await nap(3000);
  const p = await js(`return { title: document.title, wide: document.documentElement.scrollWidth, room: document.documentElement.clientWidth, font: document.fonts.check('16px "Red Hat Text"'), images: [...document.images].filter(i => !i.complete || !i.naturalWidth).map(i => i.src), copy: document.querySelectorAll('.line button').length,
    cut: [...document.querySelectorAll('pre, h1, h2:not(.unseen), h3, p')].filter(e => e.scrollWidth > e.clientWidth + 1 && e.clientWidth).map(e => e.textContent.slice(0, 40)) }`);
  say(p.title.startsWith('sTLA+'), 'the title is ' + p.title); say(p.wide <= p.room, `the page is ${p.wide} wide and has room for ${p.room}`); say(p.font, 'the font is there'); say(!p.images.length, 'pictures that are missing: ' + p.images.length); say(p.copy >= 2, p.copy + ' buttons to copy'); say(!p.cut.length, 'texts that are cut off: ' + JSON.stringify(p.cut));
  await picture('page');

  await call('POST', at + '/url', { url: new URL('check/', page).href });
  for (let i = 0; i < 20 && !await js('return crossOriginIsolated === true && document.readyState === "complete"'); i++) await nap(500);
  await nap(1000);
  console.log('threads at the same time: ' + await js('return crossOriginIsolated === true && typeof SharedArrayBuffer === "function"'));
  const run = async (name, module, configuration, expected) => {
    if (module) await js('document.getElementById("spec").value = arguments[0]; document.getElementById("cfg").value = arguments[1]', module, configuration);
    await js('document.getElementById("check").click()'); await nap(700);
    for (let i = 0; i < 360 && !await js('return document.getElementById("stop").disabled'); i++) await nap(500);
    const state = await js('return document.getElementById("state").textContent'), out = await js('return document.getElementById("out").textContent');
    say(state.startsWith(expected), `${name}: ${state}; ${(/\d+ states generated, \d+ distinct/.exec(out) ?? ['no states'])[0]}`); if (!state.startsWith(expected)) console.log(out.slice(-1500));
    await picture(name);
  };
  await run('example', null, null, 'An invariant is violated');
  await run('temporal', '---- MODULE Counter ----\nEXTENDS Naturals\nVARIABLE x\nInit == x = 0\nNext == x < 10 /\\ x\' = x + 1\nSpec == Init /\\ [][Next]_x /\\ WF_x(Next)\nReaches == <>(x = 10)\n====\n', 'SPECIFICATION Spec\nPROPERTY Reaches\nCHECK_DEADLOCK FALSE\n', 'No error found');
  await run('cube', '---- MODULE Cube ----\nEXTENDS Naturals\nVARIABLES a, b, c\nInit == a = 0 /\\ b = 0 /\\ c = 0\nNext == \\/ a < 40 /\\ a\' = a + 1 /\\ UNCHANGED <<b, c>>\n        \\/ b < 40 /\\ b\' = b + 1 /\\ UNCHANGED <<a, c>>\n        \\/ c < 40 /\\ c\' = c + 1 /\\ UNCHANGED <<a, b>>\n====\n', 'INIT Init\nNEXT Next\nCHECK_DEADLOCK FALSE\n', 'No error found');
} finally { await call('DELETE', at).catch(() => { }); }
console.log(bad ? `${bad} wrong` : 'all right'); process.exit(bad ? 1 : 0);
