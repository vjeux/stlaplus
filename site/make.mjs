// The website. `make(directory)` writes it, and `web/build.mjs` calls that. `node site/make.mjs` writes BENCHMARKS.md and out/card/card.html, from which assets/card.png is drawn.
// release.json has what a release changes: the version, the systems it is there for, and for each project its number of models, TLC's seconds and those of sTLA+ with one worker.
// `eight` has the same for the long models with eight workers, and `slower` those that TLC checks faster then.
import { cpSync, mkdirSync, readFileSync, writeFileSync } from 'node:fs';
import { dirname, join, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const here = dirname(fileURLToPath(import.meta.url)), root = resolve(here, '..');
const { version, systems, projects, eight, slower } = JSON.parse(readFileSync(join(here, 'release.json'), 'utf8'));
// The rows of the page: these projects, after all models together with one worker and the long ones with eight.
const SHOWN = [['MongoDB', 'mongodb/mongo'], ['Microsoft CCF', 'microsoft/CCF']];
const SYSTEMS = {
  mac: { name: 'Mac', file: 'macos-arm64', works: 'macOS (Apple Silicon)', short: 'macOS' },
  linux: { name: 'Linux', file: 'linux-x86_64', works: 'Linux (x86-64)', short: 'Linux' },
  arm: { name: 'Linux ARM', file: 'linux-arm64', works: 'Linux (ARM64)', short: 'Linux ARM' },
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
const rows = [row(`All ${models(all[0])}`, `Specifications from ${projects.length} public projects`, all), row(`The ${eight[0]} longest, eight workers`, `Models that take TLC more than 5 seconds`, eight),
  ...SHOWN.map(([name, project]) => { const [, ...p] = projects.find(([k]) => k.toLowerCase() === project.toLowerCase()); return row(name, `<a href="https://github.com/${project}">${project}</a> · ${models(p[0])}`, p); })].join('\n');
// With only one system there is nothing to choose.
const downloads = (systems.length === 1 ? '' : systems.map((k, i) => `      <input type="radio" name="system" id="${k}"${i ? '' : ' checked'}><label for="${k}">${SYSTEMS[k].name}</label>`).join('\n') + '\n')
  + systems.map(k => `      <div class="line ${k}"><pre><code><span>curl -L</span> <span>https://github.com/</span><span>vjeux/stlaplus/</span><span>releases/latest/download/</span><span>stla-${SYSTEMS[k].file}.tar.gz</span> <span>| tar xz</span></code></pre></div>`).join('\n');
const works = systems.includes('arm') && systems.includes('linux') ? [...systems.filter(k => k === 'mac').map(k => SYSTEMS[k].works), 'Linux (x86-64, ARM64)'] : systems.map(k => SYSTEMS[k].works);

function fill(file) {
  const s = readFileSync(join(here, file), 'utf8').replaceAll('@VERSION@', version).replace('@ROWS@', () => rows).replace('@DOWNLOADS@', () => downloads).replace('@PROJECTS@', projects.length).replace('@DOWNLOAD@', systems.length === 1 ? `Download it for ${SYSTEMS[systems[0]].works}` : 'Download it for your system')
    .replace('@SYSTEMS@', `${works.join(', ')} and Windows (in WSL 2).`).replace('@WORKS@', [...new Set(systems.map(k => SYSTEMS[k].short.replace(' ARM', '')))].concat('Windows (WSL 2)').map(x => `<b>${x}</b>`).join('<i>·</i>'));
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

Both ran with one worker on the same machine, 8 models at a time with 4 GB each. sTLA+ ran three times, and the middle one counts. TLC ran once, with Java 21 and \`-XX:+UseParallelGC\`, the fastest of six settings. The [page of version 1.0.0](https://github.com/vjeux/stlaplus/releases/tag/v1.0.0) lists the models.

| Project | Models | TLC | sTLA+ | Times as fast |
|---|---:|---:|---:|---:|
${list.join('\n')}

## With eight workers

${eight[0]} of these models take TLC more than 5 seconds with one worker. With eight, TLC takes ${time(eight[1])} for them and sTLA+ ${time(eight[2])}, so sTLA+ is ${times(eight[1] / eight[2])} times as fast. They ran one at a time.

With \`SYMMETRY\` and with temporal properties only one worker of sTLA+ searches, so more workers do not help there yet. ${slower.length} models are slower than with TLC:

| Model | Project | TLC | sTLA+ |
|---|---|---:|---:|
${slower.map(([model, project, tlc, ours]) => `| ${model} | ${project} | ${time(tlc)} | ${time(ours)} |`).join('\n')}
`);
  console.log(`${models(all[0])} of ${projects.length} projects: ${time(all[1])} and ${time(all[2])}, ${times(all[1] / all[2])} times`);
}
