// node design/build-guides.js  Writes the app's guide files (assets/guide) and assets/body.json from guide.js and muscles.js, and
// design/machines.html, a page with every machine to look over. The pictures come from design/three/pictures.js.
// Three exercises have new names; their files keep the first one, because logged workouts point to it (StartingData.kt).
const fs = require('fs'), path = require('path'), guide = require('./guide'), trains = require('./muscles');
const assets = path.join(__dirname, '../app/src/main/assets'), were = { 'Smith machine squat': 'Squat machine', 'Seated hamstring curl': 'Hamstring curl', 'Cable crunch': 'Ab crunches' }, slug = n => (were[n] || n).toLowerCase().replace(/ /g, '-'), muscles = JSON.parse(fs.readFileSync(path.join(assets, 'body/index.json'))).muscles;
for (const [name, [main, help]] of Object.entries(trains)) {
  if (!guide[name]) throw Error('No guide text for ' + name);
  for (const m of [...main, ...help]) if (!muscles.includes(m)) throw Error(`${name}: ${m} is not on the body`);
  fs.writeFileSync(path.join(assets, 'guide', slug(name) + '.json'), JSON.stringify({ name, primary: main, secondary: help, ...guide[name], source: undefined }));
}
fs.writeFileSync(path.join(assets, 'body.json'), JSON.stringify({ muscles, exercises: Object.fromEntries(Object.entries(trains).map(([n, t]) => ['start-ex-' + slug(n), t])) }));
fs.writeFileSync(path.join(__dirname, 'machines.html'), `<!doctype html><meta charset="utf-8"><title>Machines to check</title><style>body{margin:0;padding:16px;background:#12344a;color:#f0f3ec;font:17px system-ui;display:grid;grid-template-columns:repeat(auto-fill,minmax(460px,1fr));gap:20px}figure{margin:0}img{width:100%;display:block;background:#000}figcaption{padding:8px 0}</style>${Object.keys(trains).map(n => `<figure><img src="../app/src/main/assets/film/${slug(n)}.webp" alt=""><figcaption>${n}</figcaption></figure>`).join('')}`);
console.log(Object.keys(trains).length, 'guides');
