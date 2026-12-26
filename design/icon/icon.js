// node design/icon/icon.js  Draws the app's icon, a little kettlebell showing its muscles, into the app: colour, one-colour and a plain picture. Needs Chrome for the picture.
const fs = require('fs'), path = require('path'), os = require('os'), { execFileSync } = require('child_process'), res = path.join(__dirname, '../../app/src/main/res');
const cream = '#FFF7EF', shade = '#F6D9C2', ink = '#3B1A0C', cheek = '#FF9F86', sky = ['#FF8A4C', '#E24E0C'], floor = '#B93A05';
const round = (x, y, r, ry = r) => `M${x - r},${y}a${r},${ry} 0 1,0 ${2 * r},0a${r},${ry} 0 1,0 ${-2 * r},0Z`;
const arms = 'M37,64C29,66 24.5,60 28,49.5M71,64C79,66 83.5,60 80,49.5', biceps = round(31, 60.5, 5.2) + round(77, 60.5, 5.2), handle = 'M44.5,48C40.5,36 43,28.5 54,28.5S67.5,36 63.5,48', legs = 'M47,80V84M61,80V84', belly = round(54, 62, 20.5);
const smile = 'M50,66.5Q54,70.8 58,66.5', eyes = round(47, 61, 3) + round(61, 61, 3);
// [path, fill, stroke, width, turn]
const colour = [[round(54, 85.5, 17, 2.6), floor], [legs, 0, shade, 6.5], [arms, 0, shade, 6.6], [biceps, shade], [handle, 0, cream, 7.4], [belly, cream], ['M36.5,71.8A20.5,20.5 0 0,0 74.5,62A26,26 0 0,1 36.5,71.8Z', shade], [round(44.5, 51.5, 4.6, 2.6), '#FFFFFF', 0, 0, [-38, 44.5, 51.5]],
  [eyes, ink], [round(48.1, 59.9, 1.05) + round(62.1, 59.9, 1.05), '#FFFFFF'], [smile, 0, ink, 2.3], [round(41.3, 66.8, 3.2, 2.2) + round(66.7, 66.8, 3.2, 2.2), cheek]];
const w = '#FFFFFF', plain = [[legs, 0, w, 6.5], [arms, 0, w, 6.6], [biceps, w], [handle, 0, w, 7.4], [belly + eyes + 'M49.2,66Q54,72.6 58.8,66Q54,69.2 49.2,66Z', w]];
const size = .9, xml = parts => `<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">
    <!-- Made by design/icon/icon.js -->
    <group android:scaleX="${size}" android:scaleY="${size}" android:pivotX="54" android:pivotY="54" android:translateY="-1.5">
${parts.map(([d, fill, stroke, width, turn]) => { const p = `<path ${fill ? `android:fillColor="${fill}" android:fillType="evenOdd"` : `android:strokeColor="${stroke}" android:strokeWidth="${width}" android:strokeLineCap="round"`} android:pathData="${d}" />`; return '        ' + (turn ? `<group android:rotation="${turn[0]}" android:pivotX="${turn[1]}" android:pivotY="${turn[2]}">${p}</group>` : p); }).join('\n')}
    </group>
</vector>
`;
const svg = (parts, ground, corner) => `<svg xmlns="http://www.w3.org/2000/svg" viewBox="18 18 72 72" width="100%" height="100%"><defs><linearGradient id="g" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="${sky[0]}"/><stop offset="1" stop-color="${sky[1]}"/></linearGradient></defs><rect x="18" y="18" width="72" height="72" rx="${corner}" fill="${ground}"/><g transform="translate(0 -1.5) translate(54 54) scale(${size}) translate(-54 -54)">${parts.map(([d, fill, stroke, width, turn]) => `<path d="${d}" fill="${fill || 'none'}" fill-rule="evenodd"${stroke ? ` stroke="${stroke}" stroke-width="${width}" stroke-linecap="round"` : ''}${turn ? ` transform="rotate(${turn.join(' ')})"` : ''}/>`).join('')}</g></svg>`;
fs.writeFileSync(path.join(res, 'drawable/ic_launcher_fg.xml'), xml(colour)); fs.writeFileSync(path.join(res, 'drawable/ic_launcher_plain.xml'), xml(plain));
fs.writeFileSync(path.join(res, 'drawable/ic_launcher_bg.xml'), `<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">\n    <gradient android:startColor="${sky[0]}" android:endColor="${sky[1]}" android:angle="270" />\n</shape>\n`);
fs.writeFileSync(path.join(__dirname, 'buff.svg'), svg(colour, 'url(#g)', 19));
const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'icon-')), shot = (html, w, h, out) => { fs.writeFileSync(path.join(dir, 'p.html'), html); execFileSync('C:/Program Files/Google/Chrome/Application/chrome.exe', ['--headless=new', '--hide-scrollbars', '--default-background-color=00000000', `--window-size=${w},${h}`, `--user-data-dir=${path.join(dir, 'c')}`, `--screenshot=${out}`, 'file:///' + path.join(dir, 'p.html').replace(/\\/g, '/')], { stdio: 'ignore' }); };
fs.mkdirSync(path.join(res, 'mipmap-xxxhdpi'), { recursive: true }); shot(`<body style="margin:0"><div style="width:192px;height:192px">${svg(colour, 'url(#g)', 19)}</div></body>`, 192, 192, path.join(res, 'mipmap-xxxhdpi/ic_launcher.png'));
if (process.argv[2]) shot(`<body style="margin:0;display:flex;background:#777"><div style="width:300px;height:300px">${svg(colour, 'url(#g)', 19)}</div><div style="width:300px;height:300px">${svg(plain, '#3a5a78', 36)}</div><div style="width:48px;height:48px">${svg(colour, 'url(#g)', 24)}</div></body>`, 660, 300, path.resolve(process.argv[2]));
fs.rmSync(dir, { recursive: true, force: true, maxRetries: 8 });
