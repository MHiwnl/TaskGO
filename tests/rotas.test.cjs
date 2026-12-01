/* parseHash (js/core/router.js): URLs intuitivas que não são páginas próprias
   devem levar à página real (faq → ajuda, cadastro → entrar) em vez de cair na home. */
const {test}=require('node:test');
const assert=require('node:assert/strict');
const fs=require('node:fs');const path=require('node:path');const vm=require('node:vm');

function carregar(){
  const src=fs.readFileSync(path.join(__dirname,'..','js/core/router.js'),'utf8');
  const ctx={location:{hash:''},window:{addEventListener(){}}};
  vm.createContext(ctx);
  vm.runInContext(src+';this.parseHash=parseHash;',ctx);
  return (hash)=>{ctx.location.hash=hash;return ctx.parseHash();};
}

test('faq e cadastro levam à página real, não à home',()=>{
  const r=carregar();
  assert.equal(r('#/faq').page,'ajuda','#/faq deve abrir a ajuda');
  const cad=r('#/cadastro');
  assert.equal(cad.page,'entrar','#/cadastro deve abrir entrar');
  assert.equal(cad.q.tipo,'cliente','#/cadastro deve abrir em modo criar conta, não no login');
  assert.equal(r('#/cadastro?tipo=profissional').q.tipo,'profissional','tipo explícito é respeitado');
});

test('rotas normais e legadas seguem funcionando',()=>{
  const r=carregar();
  assert.equal(r('#/').page,'home');
  assert.equal(r('#/ajuda').page,'ajuda');
  const s=r('#/servicos/eletrica');
  assert.equal(s.page,'servicos');assert.equal(s.sub,'eletrica');
  const c=r('#/contratar');
  assert.equal(c.page,'app');assert.equal(c.sub,'contratar');
  const pa=r('#/painel/notificacoes');
  assert.equal(pa.page,'app','endereço antigo de painel vira área');
});
