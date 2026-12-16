const { test } = require('node:test');
const assert = require('node:assert/strict');
const http = require('node:http');
const { allowed, createProxy } = require('../dev/phoneApiProxy.cjs');
test('승인된 온보딩·프로필만 허용하고 다른 업무·경로 혼동을 차단한다', () => {
 for(const [method,path] of [['GET','/v1/topics?limit=100'],['GET','/v1/recommendations?context=onboarding'],['GET','/v1/me/follows'],['POST','/v1/me/onboarding/transitions'],['PUT','/v1/me/follows/topic/10000000-0000-4000-8000-000000000001']])assert.equal(allowed(method,path),true);
 for(const method of ['GET','PUT'])assert.equal(allowed(method,'/v1/me/profile'),true);
 for(const [method,path] of [['GET','/v1/me?userId=other'],['PUT','/v1/me/profile?userId=other'],['POST','/v1/me/profile'],['DELETE','/v1/me/profile'],['POST','/v1/assets/preparations'],['POST','/v1/me/purchase-operations'],['GET','//example.test/v1/topics'],['GET','/v1/topics/../me'],['POST','/v1/me/onboarding/transitions?x=1'],['PUT','/v1/me/follows/topic/fixture'],['GET','/v1/topics#x']])assert.equal(allowed(method,path),false);
});
test('실제 프록시의 본문·인증 전달과 외부 경로 차단을 확인한다', async () => {
 let calls=0;
 const upstream=http.createServer((req,res)=>{calls++;let data='';req.on('data',x=>data+=x);req.on('end',()=>{
  assert.equal(req.headers.authorization,'Bearer synthetic');assert.equal(data,'{"nextStep":"interests"}');
  res.writeHead(200,{'Content-Type':'application/json','X-Request-Id':'synthetic','Retry-After':'1'}).end('{"ok":true}');
 });});
 await new Promise(r=>upstream.listen(0,'127.0.0.1',r));const proxy=createProxy(upstream.address().port);
 await new Promise(r=>proxy.listen(0,'127.0.0.1',r));
 try{
  const origin='http://127.0.0.1:'+proxy.address().port;
  const response=await fetch(origin+'/v1/me/onboarding/transitions',{method:'POST',headers:{Authorization:'Bearer synthetic'},body:'{"nextStep":"interests"}'});
  assert.equal(response.status,200);assert.equal(response.headers.get('x-request-id'),'synthetic');assert.equal(response.headers.get('cache-control'),'private, no-store');
  assert.equal((await fetch(origin+'/v1/me/profile?userId=other')).status,404);assert.equal(calls,1);
 }finally{proxy.closeAllConnections();upstream.closeAllConnections();await Promise.all([new Promise(r=>proxy.close(r)),new Promise(r=>upstream.close(r))]);}
});
