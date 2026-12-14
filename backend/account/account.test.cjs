const test = require('node:test');
const assert = require('node:assert/strict');
const {accountApi} = require('./server.cjs');
const {DatabaseSync} = require('node:sqlite');
const {createServer} = require('node:http');

async function setup(t,ttl) {
  const db = new DatabaseSync(':memory:');
  const server = createServer(accountApi(db,require('node:crypto').randomBytes(32),ttl).handler);
  await new Promise(resolve => server.listen(0,'127.0.0.1',resolve));
  t.after(()=>{ server.close(); db.close(); });
  return async (method,path,status,body,token) => {
    const res = await fetch('http://127.0.0.1:'+server.address().port+'/api/account/'+path,{
      method,headers:{'Content-Type':'application/json',Authorization:'Bearer '+token},
      body:JSON.stringify(body)
    });
    assert.equal(res.status,status,path);
    return res.json();
  };
}
const user = {phone:'0000000001',password:require('node:crypto').randomBytes(16).toString('hex'),displayName:'Hải'};
test('registration, login, profile, session isolation and revocation', async t=>{
  const call = await setup(t);
  await call('POST','register',400,{...user,password:'short'});
  const a = await call('POST','register',201,user);
  assert.deepEqual(Object.keys(a.user).sort(),['displayName','id','phone']);
  await call('POST','register',409,user);
  await call('POST','login',401,{...user,password:'wrongPass'});
  const b = await call('POST','login',200,user);
  await call('GET','me',401,undefined,b.token+'x');
  await call('PATCH','me',400,{displayName:' '},a.token);
  await call('PATCH','me',200,{displayName:'An'},a.token);
  assert.equal((await call('GET','me',200,undefined,b.token)).user.displayName,'An');
  await call('POST','logout',200,{},a.token);
  await call('GET','me',401,undefined,a.token);
  await call('GET','me',200,undefined,b.token);
});
test('expired token', async t=>{
  const call = await setup(t,0);
  const a = await call('POST','register',201,user);
  await call('GET','me',401,undefined,a.token);
});
test('emulator health probe requires no credentials', async t=>{
  const call = await setup(t);
  assert.deepEqual(await call('GET','health',200),{service:'StudyTalk',ok:true});
});
