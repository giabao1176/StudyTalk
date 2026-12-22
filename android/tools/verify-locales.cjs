// Checks that every translatable Android string/plural has matching English and Vietnamese keys/placeholders.
const fs = require('node:fs');
const path = require('node:path');

const root = path.join(__dirname, '..', 'app', 'src', 'main', 'res');
const english = path.join(root, 'values');
const vietnamese = path.join(root, 'values-vi');
const formatToken = /%(?:\d+\$)?[sd]/g;

function resources(file) {
    const xml = fs.readFileSync(file, 'utf8');
    const found = new Map();
    const tags = /<(string|plurals)\b([^>]*)>([\s\S]*?)<\/\1>/g;
    for (const match of xml.matchAll(tags)) {
        const [, type, attributes, body] = match;
        if (/\btranslatable\s*=\s*"false"/.test(attributes)) continue;
        const name = /\bname\s*=\s*"([^"]+)"/.exec(attributes)?.[1];
        if (!name) throw new Error('Resource without name in ' + file);
        if (found.has(name)) throw new Error('Duplicate resource ' + name + ' in ' + file);
        const tokens = [...new Set(body.match(formatToken) || [])].sort();
        found.set(name, { type, tokens });
    }
    return found;
}

let checked = 0;
for (const entry of fs.readdirSync(english, { withFileTypes: true })) {
    if (!entry.isFile() || !entry.name.endsWith('.xml')) continue;
    const enPath = path.join(english, entry.name);
    const en = resources(enPath);
    if (!en.size) continue;
    const viPath = path.join(vietnamese, entry.name);
    if (!fs.existsSync(viPath)) throw new Error('Missing Vietnamese resource file: ' + entry.name);
    const vi = resources(viPath);
    for (const [name, englishResource] of en) {
        const vietnameseResource = vi.get(name);
        if (!vietnameseResource) throw new Error('Missing Vietnamese key ' + entry.name + ':' + name);
        if (vietnameseResource.type !== englishResource.type) throw new Error('Different resource type for ' + name);
        if (vietnameseResource.tokens.join(',') !== englishResource.tokens.join(','))
            throw new Error('Different format placeholders for ' + entry.name + ':' + name);
        checked++;
    }
    for (const name of vi.keys()) if (!en.has(name)) throw new Error('Vietnamese-only key ' + entry.name + ':' + name);
}
console.log('PASS English/Vietnamese resources: ' + checked + ' matching string/plural keys and format placeholders.');
