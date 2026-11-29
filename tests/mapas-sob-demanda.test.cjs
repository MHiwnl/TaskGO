/* Leaflet carrega sob demanda (js/core/utils.js carregarLeaflet): toda tela com mapa precisa pedir o carregamento.
   Regressão: o rastreio do modo real saía com "if(!window.L)return" e, junto, o profissional não compartilhava o GPS.
   Rodar: npm test */
const {test}=require('node:test');
const assert=require('node:assert/strict');
const fs=require('node:fs');const path=require('node:path');const vm=require('node:vm');

function chamar(arquivo,expr,extra){
  const pedidos=[];
  const no={isConnected:true,textContent:''};
  const ctx=Object.assign({console,Promise,acoes(){},closeModal(){},go(){},informarChegada(){},setTimeout:()=>0,clearTimeout(){},setInterval:()=>0,clearInterval(){},
    $:()=>no,document:{getElementById:()=>no,querySelector:()=>no,addEventListener(){}},
    carregarLeaflet:()=>{pedidos.push(arquivo);return new Promise(()=>{});}},extra);
  ctx.window=ctx;ctx.addEventListener=()=>{};vm.createContext(ctx);
  vm.runInContext(fs.readFileSync(path.join(__dirname,'..',arquivo),'utf8'),ctx);
  vm.runInContext(expr,ctx);
  return pedidos.length;
}

test('rastreio do pedido pede o Leaflet (modo real)',()=>{
  assert.equal(chamar('js/painel/rastreio.js','ligarRastreio({id:"p1"})'),1);
});
test('área de atendimento pede o Leaflet',()=>{
  assert.equal(chamar('js/painel/area-atendimento.js','montarMapaArea()'),1);
});
test('chamar agora pede o Leaflet',()=>{
  assert.equal(chamar('js/painel/chamar-agora.js','ligarChamando()'),1);
});
