// node design/three/pictures.js [films|bodies]  Renders the 3D page into the app's pictures: assets/film and assets/body for dark mode, film-day and body-day for light. Run it after changing a pose, a machine or the Threads look.
const http = require('http'), fs = require('fs'), path = require('path'), os = require('os'), { spawn } = require('child_process');
const assets = path.join(__dirname, '../../app/src/main/assets'), three = path.join(assets, 'three'), type = { '.html': 'text/html', '.js': 'text/javascript', '.json': 'application/json' }, only = process.argv[2] || '';
let saved = 0, bytes = 0, finished = false; for (const d of ['film', 'body', 'film-day', 'body-day']) fs.mkdirSync(path.join(assets, d), { recursive: true });
const srv = http.createServer((q, r) => {
  const p = path.posix.normalize(decodeURIComponent(q.url.split('?')[0]));
  if (p.startsWith('/save/')) { const parts = []; q.on('data', d => parts.push(d)); q.on('end', () => { r.end(); const name = p.slice(6); if (name === 'done') { finished = true; return chrome.kill(); } if (!/^(film|body)(-day)?\/[a-z-]+\.(webp|png|json)$/.test(name)) return console.log('refused', name); const b = Buffer.concat(parts); fs.writeFileSync(path.join(assets, name), b); saved++; bytes += b.length; }); return; }
  const f = p === '/pictures.html' ? path.join(__dirname, 'pictures.html') : p === '/archivo.ttf' ? path.join(assets, '../res/font/archivo.ttf') : p.startsWith('/guide/') ? path.join(assets, p) : path.join(three, p);
  if (!fs.existsSync(f)) { r.statusCode = 404; return r.end(); } r.setHeader('content-type', type[path.extname(f)] || 'application/octet-stream'); fs.createReadStream(f).pipe(r);
});
let chrome; srv.listen(0, '127.0.0.1', () => {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'pics-')); let log = '';
  chrome = spawn('C:/Program Files/Google/Chrome/Application/chrome.exe', ['--headless=new', '--enable-logging=stderr', '--force-device-scale-factor=3', '--enable-unsafe-swiftshader', '--remote-debugging-port=0', `--user-data-dir=${dir}`, '--window-size=1300,1000', `http://127.0.0.1:${srv.address().port}/pictures.html${only ? `?only=${only}` : ''}`]);
  chrome.stderr.on('data', d => log += d); const kill = setTimeout(() => chrome.kill(), 280000);
  chrome.on('exit', () => { clearTimeout(kill); console.log(log.split('\n').filter(l => /CONSOLE/.test(l) && !/fps/.test(l)).map(l => l.replace(/^.*?CONSOLE[^\]]*\] /, '')).slice(0, 12).join('\n')); console.log(finished ? 'done,' : 'STOPPED EARLY,', saved, 'files,', (bytes / 1024).toFixed(0), 'KB'); srv.close(); srv.closeAllConnections(); setTimeout(() => fs.rmSync(dir, { recursive: true, force: true, maxRetries: 8 }), 500); });
});
