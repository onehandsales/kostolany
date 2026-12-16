const { Buffer } = require('node:buffer');
const http=require('node:http');
// 휴대폰 시험에서 승인한 인증·온보딩·본인 프로필 경로만 loopback Spring으로 전달한다.
function allowed(method, raw) {
 if (typeof raw !== 'string' || !raw.startsWith('/') || raw.startsWith('//') || raw.includes('#')) return false;
 const [path, query] = raw.split('?');
 if (['GET /v1/me','GET /v1/me/onboarding','PUT /v1/me/bootstrap','POST /v1/me/onboarding/transitions','GET /v1/me/profile','PUT /v1/me/profile'].includes(method+' '+path)) return query === undefined;
 if (method === 'GET' && ['/v1/topics','/v1/recommendations','/v1/me/follows'].includes(path)) return true;
 return method === 'PUT' && query === undefined && /^\/v1\/me\/follows\/(writer|publication|topic)\/[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}$/i.test(path);
}
const maxBytes=1024*1024;
const reply=(res,status)=>{if(!res.writableEnded)res.writeHead(status,{'Content-Type':'application/json','Cache-Control':'private, no-store'}).end(JSON.stringify({error:'Development connection unavailable'}));};
function createProxy(port=8080){
 if(!Number.isInteger(port)||port<1||port>65535)throw Error('Invalid local port');
 const server=http.createServer(async(req,res)=>{
  if(!allowed(req.method,req.url)){req.resume();reply(res,404);return;}
  if(req.rawHeaders.filter((x,i)=>i%2===0&&x.toLowerCase()==='authorization').length>1){req.resume();reply(res,400);return;}
  let size=0;const parts=[];
  try{for await(const chunk of req){size+=chunk.length;if(size>maxBytes){reply(res,413);return;}parts.push(chunk);}}catch{reply(res,400);return;}
  const headers={'content-length':String(size)};
  for(const name of ['authorization','content-type','accept','x-request-id'])if(typeof req.headers[name]==='string')headers[name]=req.headers[name];
  const up=http.request({host:'127.0.0.1',port,path:req.url,method:req.method,headers},response=>{
   let total=0;const body=[];
   response.on('data',chunk=>{total+=chunk.length;if(total>maxBytes){up.destroy();reply(res,502);}else body.push(chunk);});
   response.on('end',()=>{if(res.writableEnded)return;const out={'Cache-Control':'private, no-store'};for(const name of ['content-type','x-request-id','retry-after'])if(response.headers[name])out[name]=response.headers[name];res.writeHead(response.statusCode,out).end(Buffer.concat(body));});
   response.on('error',()=>reply(res,502));
  });
  up.setTimeout(20000,()=>up.destroy());up.on('error',()=>reply(res,502));
  res.on('close',()=>{if(!res.writableEnded)up.destroy();});
  up.end(Buffer.concat(parts));
 });
 server.headersTimeout=10000;server.requestTimeout=25000;return server;
}
module.exports={createProxy,allowed};
if(require.main===module){const server=createProxy();server.listen(0,'127.0.0.1',()=>process.stdout.write(JSON.stringify({pid:process.pid,port:server.address().port,loopbackOnly:true,routes:10})+'\n'));for(const s of ['SIGTERM','SIGINT'])process.on(s,()=>server.close());}
