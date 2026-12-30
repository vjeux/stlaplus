// The website. `make(directory)` writes it, and `web/build.mjs` calls that. `node site/make.mjs` writes BENCHMARKS.md and out/card/card.html, from which assets/card.png is drawn.
// release.json has what a release changes: the version, the systems it is there for, and for each project its number of models, TLC's seconds and those of sTLA+ with one worker.
// `eight` has the same for the long models with eight workers, and `slower` those that TLC checks faster then.
// `measured` is the version that was measured, if a later one is as fast.
import { cpSync, mkdirSync, readFileSync, writeFileSync } from 'node:fs';
import { dirname, join, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const here = dirname(fileURLToPath(import.meta.url)), root = resolve(here, '..');
const { version, measured = version, systems, projects, eight, slower } = JSON.parse(readFileSync(join(here, 'release.json'), 'utf8'));
// The rows of the page: these projects, after all models together with one worker and the long ones with eight.
const SHOWN = [['MongoDB', 'mongodb/mongo'], ['Microsoft CCF', 'microsoft/CCF']];
const SYSTEMS = {
  mac: { name: 'Mac', file: 'macos-arm64', on: 'macOS', kind: 'Apple Silicon' },
  intel: { name: 'Intel Mac', file: 'macos-x86_64', on: 'macOS', kind: 'Intel' },
  linux: { name: 'Linux', file: 'linux-x86_64', on: 'Linux', kind: 'x86-64' },
  arm: { name: 'Linux ARM', file: 'linux-arm64', on: 'Linux', kind: 'ARM64' },
  windows: { name: 'Windows', file: 'windows-x86_64', on: 'Windows', kind: 'x86-64' },
};

const all = projects.reduce((a, p) => a.map((x, i) => x + p[i + 1]), [0, 0, 0]), two = x => String(x).padStart(2, '0');
function time(s) {
  if (s >= 3599.5) { const m = Math.round(s / 60); return `${Math.floor(m / 60)}h ${two(m % 60)}m`; }
  if (s >= 59.5) return `${Math.floor(Math.round(s) / 60)}m ${two(Math.round(s) % 60)}s`;
  return s >= 9.95 ? `${s.toFixed(0)}s` : s >= .995 ? `${s.toFixed(1)}s` : `${s.toFixed(2)}s`;
}
const times = x => x >= 9.95 ? x.toFixed(0) : x.toFixed(1), models = k => `${k.toLocaleString('en-US')} model${k === 1 ? '' : 's'}`;
// A blue part that is too short for its time has it on its right.
const row = (name, about, [, tlc, ours]) => `  <article${ours / tlc < .2 ? ' class="far"' : ''} style="--times:${(tlc / ours).toFixed(2)}"><h3>${name}</h3><p>${about}</p><div class="bar"><b><span>sTLA+</span> <i>${time(ours)}</i></b><strong><span>TLC</span> <i>${time(tlc)}</i></strong></div><div class="times">${times(tlc / ours)}× <small>faster</small></div></article>`;
const rows = [row(`All ${models(all[0])}`, `Specifications from ${projects.length} public projects`, all), row(`${eight[0]} long models, eight workers`, `More than 5 seconds each with TLC and one worker`, eight),
  ...SHOWN.map(([name, project]) => { const [, ...p] = projects.find(([k]) => k.toLowerCase() === project.toLowerCase()); return row(name, `<a href="https://github.com/${project}">${project}</a> · ${models(p[0])}`, p); })].join('\n');
const part = t => `<span>${t}</span>`, FROM = ['https://github.com/', 'vjeux/stlaplus/', 'releases/latest/download/'];
// Two commands on Windows, because the old command prompt and PowerShell have nothing in common that stands between two. There, `curl` alone can be something else.
const get = k => k === 'windows' ? `${part('curl.exe -LO')} ${[...FROM, 'stla-windows-x86_64.zip'].map(part).join('')}<br>\n${part('tar -xf')} ${part('stla-windows-x86_64.zip')}`
  : `${part('curl -L')} ${[...FROM, `stla-${SYSTEMS[k].file}.tar.gz`].map(part).join('')} ${part('| tar xz')}`;
// With only one system there is nothing to choose.
const downloads = (systems.length === 1 ? '' : systems.map((k, i) => `      <input type="radio" name="system" id="${k}"${i ? '' : ' checked'}><label for="${k}">${SYSTEMS[k].name}</label>`).join('\n') + '\n')
  + systems.map(k => `      <div class="line ${k}"><pre><code>${get(k)}</code></pre></div>`).join('\n');
// The old command prompt only knows a path with `\\`.
const uses = [['./stla/stla', systems.filter(k => k !== 'windows')], ['.\\stla\\stla', systems.filter(k => k === 'windows')]].filter(([, l]) => l.length).map(([p, l]) => `      <div class="line ${l.join(' ')}"><pre><code>${part(p + ' tlc')} ${part('MySpec')}</code></pre></div>`).join('\n');
const on = [...new Set(systems.map(k => SYSTEMS[k].on))], works = on.map(o => `${o} (${systems.filter(k => SYSTEMS[k].on === o).map(k => SYSTEMS[k].kind).join(', ')})`);

function fill(file) {
  const s = readFileSync(join(here, file), 'utf8').replaceAll('@VERSION@', version).replace('@ROWS@', () => rows).replace('@DOWNLOADS@', () => downloads).replace('@USES@', () => uses).replace('@PROJECTS@', projects.length).replace('@DOWNLOAD@', systems.length === 1 ? `Download it for ${works[0]}` : 'Download it for your system')
    .replace('@SYSTEMS@', `${works.slice(0, -1).join(', ')} and ${works.at(-1)}.`).replace('@WORKS@', on.map(x => `<b>${x}</b>`).join('<i>·</i>'));
  if (/@[A-Z]+@/.test(s)) throw new Error(`${file}: ${/@[A-Z]+@/.exec(s)[0]} is left open`);
  return s;
}

export function make(to) {
  mkdirSync(to, { recursive: true }); writeFileSync(join(to, 'index.html'), fill('page.html')); cpSync(join(here, 'style.css'), join(to, 'style.css')); cpSync(join(here, 'assets'), join(to, 'assets'), { recursive: true });
}

if (process.argv[1] && resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
  const card = join(root, 'out/card'); mkdirSync(card, { recursive: true }); cpSync(join(here, 'assets'), join(card, 'assets'), { recursive: true }); writeFileSync(join(card, 'card.html'), fill('card.html'));
  const list = [...projects].sort((a, b) => b[2] - a[2]).map(([k, n, tlc, ours]) => `| [${k}](https://github.com/${k}) | ${n.toLocaleString('en-US')} | ${time(tlc)} | ${time(ours)} | ${times(tlc / ours)}× |`);
  writeFileSync(join(root, 'BENCHMARKS.md'), `# sTLA+ ${version} and TLC on public specifications

${models(all[0])} from ${projects.length} projects that companies and foundations have published on GitHub. TLC takes ${time(all[1])} for all of them and sTLA+ ${time(all[2])}, so sTLA+ is ${times(all[1] / all[2])} times as fast. Exit codes and numbers of states are the same in all of them.

Both ran with one worker on the same machine, 8 models at a time with 4 GB each, once for each model. TLC ran with Java 21 and \`-XX:+UseParallelGC\`, the fastest of six settings. The [page of version 1.0.0](https://github.com/vjeux/stlaplus/releases/tag/v1.0.0) lists the models.${measured === version ? '' : ` This was measured with version ${measured}; ${version} takes about as long, see its [page](https://github.com/vjeux/stlaplus/releases/tag/v${version}).`}

| Project | Models | TLC | sTLA+ | Times as fast |
|---|---:|---:|---:|---:|
${list.join('\n')}

## With eight workers

${eight[0]} of these models are long: with one worker, TLC needs more than 5 seconds for each of them. With eight, it takes ${time(eight[1])} for them and sTLA+ ${time(eight[2])}, so sTLA+ is ${times(eight[1] / eight[2])} times as fast. They ran one at a time. Exit codes are the same in all but one: that model has two errors, and with several workers TLC does not always report the same one.

${Number((measured).split('.')[1]) < 36 ? `With temporal properties only one worker of sTLA+ ${measured} searches; since version 1.36.0 several do. ` : ''}${slower.length ? `${slower.length} models are slower than with TLC:

| Model | Project | TLC | sTLA+ |
|---|---|---:|---:|
${slower.map(([model, project, tlc, ours]) => `| ${model} | ${project} | ${time(tlc)} | ${time(ours)} |`).join('\n')}` : 'None of these models is slower than with TLC.'}
`);
  console.log(`${models(all[0])} of ${projects.length} projects: ${time(all[1])} and ${time(all[2])}, ${times(all[1] / all[2])} times`);
}
