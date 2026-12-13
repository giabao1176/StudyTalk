const {DatabaseSync} = require('node:sqlite');
const {randomBytes, randomUUID, createHmac, timingSafeEqual, scrypt} = require('node:crypto');
const derive = require('node:util').promisify(scrypt);
const http = require('node:http');

function accountApi(db, secret, ttl = 86400) {
  if (!secret || Buffer.byteLength(secret) < 32) throw Error('JWT_SECRET needs at least 32 bytes');
  db.exec(`
    CREATE TABLE IF NOT EXISTS account_users (
      id TEXT PRIMARY KEY, phone TEXT UNIQUE NOT NULL, displayName TEXT NOT NULL,
      salt TEXT NOT NULL, digest TEXT NOT NULL);
    CREATE TABLE IF NOT EXISTS account_sessions (
      jti TEXT PRIMARY KEY, userId TEXT NOT NULL REFERENCES account_users(id), exp INTEGER NOT NULL);
  `);
  const encode = value => Buffer.from(JSON.stringify(value)).toString('base64url');
  const header = encode({alg:'HS256',typ:'JWT'});
  const sign = data => createHmac('sha256',secret).update(data).digest('base64url');
  const now = () => Math.floor(Date.now()/1000);
  const profile = id => db.prepare('SELECT id,phone,displayName FROM account_users WHERE id=?').get(id);

  function authenticate(auth = '') {
    const match = /^Bearer ([\w-]+)\.([\w-]+)\.([\w-]+)$/.exec(auth);
    if (!match || match[1] !== header) return null;
    const sig = sign(header+'.'+match[2]);
    if (sig.length !== match[3].length ||
        !timingSafeEqual(Buffer.from(sig),Buffer.from(match[3]))) return null;
    const payload = JSON.parse(Buffer.from(match[2],'base64url'));
    return payload.exp > now() && db.prepare(
      'SELECT userId,jti FROM account_sessions WHERE jti=? AND userId=? AND exp>?'
    ).get(payload.jti,payload.sub,now()) || null;
  }

  const attempts = new Map();
  async function handler(req,res,next) {
    const path = req.url.split('?')[0];
    if (!path.startsWith('/api/account/') && next) return next();
    const route = req.method+' '+path;
    function send(status, data={}) {
      res.writeHead(status,{'Content-Type':'application/json','Cache-Control':'no-store'});
      res.end(JSON.stringify(data));
    }
    try {
      if (route === 'GET /api/account/health') return send(200,{service:'StudyTalk',ok:true});
      let body = req.body;
      if (['POST','PATCH'].includes(req.method) && !body) {
        let raw = '';
        req.setEncoding('utf8');
        for await (const chunk of req) {
          raw += chunk;
          if (raw.length > 4096) return send(413);
        }
        try { body = JSON.parse(raw || '{}'); } catch { return send(400); }
      }
      const name = typeof body?.displayName === 'string' ? body.displayName.trim() : '';
      const validName = name.length >= 1 && name.length <= 60 && !/[\x00-\x1f]/.test(name);
      const register = route === 'POST /api/account/register';
      if (register || route === 'POST /api/account/login') {
        const ip = req.socket.remoteAddress;
        for (const [key,v] of attempts) if (v.until <= now()) attempts.delete(key);
        const counter = attempts.get(ip) || {count:0,until:now()+60};
        attempts.set(ip,counter);
        if (++counter.count > 20) return send(429);
        const {phone,password} = body || {};
        if (typeof phone !== 'string' || !/^0[0-9]{9}$/.test(phone) ||
            typeof password !== 'string' || password.length < 8 || password.length > 128 ||
            (register && !validName)) return send(400);
        const user = db.prepare('SELECT * FROM account_users WHERE phone=?').get(phone);
        const salt = register || !user ? randomBytes(16).toString('hex') : user.salt;
        const key = await derive(password,salt,64);
        let id;
        if (register) {
          id = randomUUID();
          const insert = db.prepare('INSERT INTO account_users VALUES(?,?,?,?,?) ON CONFLICT(phone) DO NOTHING');
          if (!insert.run(id,phone,name,salt,key.toString('hex')).changes) return send(409);
        } else {
          if (!user || !timingSafeEqual(key,Buffer.from(user.digest,'hex'))) return send(401);
          id = user.id;
        }
        const jti = randomUUID(), exp = now()+ttl;
        db.prepare('DELETE FROM account_sessions WHERE exp<=?').run(now());
        db.prepare('INSERT INTO account_sessions VALUES(?,?,?)').run(jti,id,exp);
        const data = header+'.'+encode({sub:id,jti,exp});
        return send(register ? 201 : 200,{token:data+'.'+sign(data),user:profile(id)});
      }
      const session = authenticate(req.headers.authorization);
      if (!session) return send(401);
      if (route === 'POST /api/account/logout') {
        db.prepare('DELETE FROM account_sessions WHERE jti=?').run(session.jti);
        return send(200);
      }
      if (route === 'PATCH /api/account/me') {
        if (!validName) return send(400);
        db.prepare('UPDATE account_users SET displayName=? WHERE id=?').run(name,session.userId);
      } else if (route !== 'GET /api/account/me') return send(404);
      return send(200,{user:profile(session.userId)});
    } catch { return send(500); }
  }
  return {handler,authenticate};
}
module.exports = {accountApi};
if (require.main === module) {
  const db = new DatabaseSync(__dirname+'/dev.sqlite');
  const secret = process.env.JWT_SECRET || randomBytes(32);
  const server = http.createServer(accountApi(db,secret).handler);
  server.on('error',e=>{ console.error(e.code === 'EADDRINUSE' ? 'Port 8080 is already in use.' : e.message); process.exitCode=1; });
  server.listen(8080,'127.0.0.1',
    () => console.log('StudyTalk ready - http://127.0.0.1:8080/api/account/health - Keep this window open'));
}
