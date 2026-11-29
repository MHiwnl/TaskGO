/* CSP sem 'unsafe-inline': nenhum atributo de evento no HTML nem javascript: nos arquivos já migrados
   para js/core/acoes.js, e toda ação usada em data-click="nome" (etc.) está registrada com acoes({...}).
   Ao migrar um arquivo, acrescente-o em MIGRADOS. No fim da migração, TODOS = true.
   Rodar: npm test */
const {test}=require('node:test');
const assert=require('node:assert/strict');
const fs=require('node:fs');const path=require('node:path');
const RAIZ=path.join(__dirname,'..');
const TODOS=false;
const MIGRADOS=['js/core/acessibilidade.js','js/core/acoes.js','js/app/render.js','js/core/confirmar.js','js/core/face-verification.js','js/core/state.js','js/core/utils.js','js/core/layout.js','js/core/payments-safety.js','js/core/seletor-servico.js','js/pages/acessibilidade.js','js/pages/contato.js','js/pages/celular.js','js/pages/contratar.js','js/pages/entrar.js','js/pages/entrar-google.js','js/pages/faq.js','js/pages/home.js','js/pages/profissionais.js','js/pages/time.js','js/painel/agenda.js','js/painel/ajuda-rapida.js','js/painel/area-atendimento.js','js/painel/area.js','js/painel/avaliacoes.js','js/painel/avisos-conta.js','js/painel/avisos.js','js/painel/carteira-direta.js','js/painel/carteira.js','js/painel/categorias-pro.js','js/painel/chamar-agora.js','js/painel/contadores.js','js/painel/denuncias.js','js/painel/equipe.js','js/painel/financeiro-admin.js','js/painel/foto-editor.js','js/painel/fotos.js','js/painel/inicio.js','js/painel/mensagens.js','js/painel/moderacao.js','js/painel/notificacoes.js','js/painel/oportunidades.js','js/painel/pedidos.js','js/painel/rastreio.js','js/painel/suporte.js','js/painel/visao-geral.js'];

function arquivosJs(dir){return fs.readdirSync(path.join(RAIZ,dir),{withFileTypes:true}).flatMap(d=>d.isDirectory()?arquivosJs(dir+'/'+d.name):d.name.endsWith('.js')?[dir+'/'+d.name]:[]);}
const lista=()=>TODOS?[...arquivosJs('js'),'index.html']:MIGRADOS;
const ler=f=>fs.readFileSync(path.join(RAIZ,f),'utf8');

test('arquivos migrados sem on*= nem javascript:',()=>{
  const achados=[];
  for(const f of lista()){
    ler(f).split('\n').forEach((l,i)=>{
      if(/(^|[^\w.$-])on[a-z]+\s*=\s*\\?["']/.test(l)||/javascript:/i.test(l))achados.push(f+':'+(i+1)+' '+l.trim().slice(0,90));
    });
  }
  assert.deepEqual(achados,[]);
});

test('toda ação usada no HTML dos arquivos migrados está registrada',()=>{
  /* Texto de todos os acoes({...}) do projeto: o nome precisa aparecer como chave (nome, nome: ou nome( ). */
  const registros=arquivosJs('js').map(ler).flatMap(t=>t.split(/\bacoes\(\{/).slice(1).map(s=>'{'+s)).join('\n');
  const faltando=[];
  for(const f of lista()){
    for(const m of ler(f).matchAll(/data-(?:click|input|change|submit|keydown|focusin|focusout|pointerdown|pointermove|focus|blur|mouseenter|mouseleave|error|load)="([A-Za-z_$][\w$]*)"/g)){
      if(!new RegExp('[\\s,{]'+m[1].replace(/\$/g,'\\$')+'\\s*[,:(}\\n]').test(registros))faltando.push(f+': '+m[1]);
    }
  }
  assert.deepEqual([...new Set(faltando)],[]);
});
