/* js/core/acoes.js: delegação de eventos que substitui onclick="..." (CSP sem 'unsafe-inline').
   Rodar: npm test */
const {test}=require('node:test');
const assert=require('node:assert/strict');
const fs=require('node:fs');const path=require('node:path');const vm=require('node:vm');

function carregar(){
  const ouvintes={};const erros=[];
  const ctx={console:{error:m=>erros.push(m)},JSON,Array,Object,
    document:{addEventListener:(t,fn,cap)=>{(ouvintes[t+(cap?':cap':'')]=ouvintes[t+(cap?':cap':'')]||[]).push(fn);}}};
  vm.createContext(ctx);
  vm.runInContext(fs.readFileSync(path.join(__dirname,'..','js','core','acoes.js'),'utf8'),ctx);
  ctx.disparar=(tipo,target,extra)=>{const ev=Object.assign({target,defaultPrevented:false,preventDefault(){this.defaultPrevented=true;}},extra);
    (ouvintes[tipo]||ouvintes[tipo+':cap']||[]).forEach(f=>f(ev));return ev;};
  ctx.erros=erros;return ctx;
}
/* Elemento falso: dataset e closest(seletor [data-x]) subindo pelos pais. */
function el(dataset,pai,extra){
  const e=Object.assign({dataset,parent:pai},extra);
  /* Aceita seletores como [data-click] e [data-click][data-sempre]. */
  e.closest=sel=>{const ks=[...sel.matchAll(/\[data-([\w-]+)\]/g)].map(m=>m[1].replace(/-(\w)/g,(x,c)=>c.toUpperCase()));let n=e;while(n){if(n.dataset&&ks.every(k=>n.dataset[k]!==undefined))return n;n=n.parent;}return null;};
  return e;
}

test('clique chama a ação registrada com os args do JSON e o this no elemento',()=>{
  const ctx=carregar();let rec;
  vm.runInContext('acoes({salvar(a,b){globalThis.r=[this.id,a,b];}})',ctx);
  const botao=el({click:'salvar',args:JSON.stringify(['o"i<b>',3])},null,{id:'b1'});
  ctx.disparar('click',el({},botao));   // clique no ícone dentro do botão
  assert.deepEqual(JSON.parse(vm.runInContext('JSON.stringify(r)',ctx)),['b1','o"i<b>',3]);
});
test('data-com anexa valor, checked, elemento e evento depois dos args',()=>{
  const ctx=carregar();
  vm.runInContext('acoes({campo(k,v,c,e,ev){globalThis.r=[k,v,c,e.id,ev.tipo];}})',ctx);
  const c=el({input:'campo',args:'["hora"]',com:'valor|checked|el|ev'},null,{id:'c1',value:'10:00',checked:true});
  ctx.disparar('input',c,{tipo:'input'});
  assert.deepEqual(JSON.parse(vm.runInContext('JSON.stringify(r)',ctx)),['hora','10:00',true,'c1','input']);
});
test('nome não registrado não executa nada (HTML injetado não chama função global)',()=>{
  const ctx=carregar();
  vm.runInContext('globalThis.apagar=()=>{globalThis.apagou=true;}',ctx);
  ctx.disparar('click',el({click:'apagar'}));
  assert.equal(vm.runInContext('globalThis.apagou',ctx),undefined);
  assert.match(ctx.erros[0],/não registrada: apagar/);
});
test('submit sempre impede o envio padrão, mesmo se a ação quebrar',()=>{
  const ctx=carregar();
  vm.runInContext('acoes({enviar(){throw new Error("quebrou");}})',ctx);
  const f=el({submit:'enviar'});let ev;
  assert.throws(()=>{ctx.disparar('submit',f,{marca(e){ev=e;}});},/quebrou/);
  ev=ctx.disparar('submit',el({submit:'naoExiste'}));
  assert.equal(ev.defaultPrevented,true);
});
test('mouseenter só no próprio alvo: o filho não dispara o pai',()=>{
  const ctx=carregar();
  vm.runInContext('globalThis.n=0;acoes({entrar(){globalThis.n++;}})',ctx);
  const pai=el({mouseenter:'entrar'});const filho=el({},pai);
  ctx.disparar('mouseenter',filho);assert.equal(vm.runInContext('n',ctx),0);
  ctx.disparar('mouseenter',pai);assert.equal(vm.runInContext('n',ctx),1);
});
test('teclaAtiva: Enter e espaço clicam, outras teclas não',()=>{
  const ctx=carregar();let cliques=0;
  const b=el({keydown:'teclaAtiva',com:'ev'},null,{click(){cliques++;}});
  ctx.disparar('keydown',b,{key:'Enter'});ctx.disparar('keydown',b,{key:' '});ctx.disparar('keydown',b,{key:'a'});
  assert.equal(cliques,2);
});
test('data-args inválido não executa',()=>{
  const ctx=carregar();
  vm.runInContext('globalThis.n=0;acoes({f(){globalThis.n++;}})',ctx);
  ctx.disparar('click',el({click:'f',args:'[1,'}));
  assert.equal(vm.runInContext('n',ctx),0);
});

test('data-sempre: clique num botão dentro do card também aciona o card (só ele, não outros pais)',()=>{
  const ctx=carregar();
  vm.runInContext('globalThis.r=[];acoes({card(){globalThis.r.push("card")},botao(){globalThis.r.push("botao")},lista(){globalThis.r.push("lista")}})',ctx);
  const lista=el({click:'lista'});
  const card=el({click:'card',sempre:''},lista);
  const botao=el({click:'botao'},card);
  for(const e of [lista,card,botao])e.parentElement=e.parent||null;
  ctx.disparar('click',botao);
  assert.deepEqual(JSON.parse(vm.runInContext('JSON.stringify(r)',ctx)),['botao','card']);
});
