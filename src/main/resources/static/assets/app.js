const $ = (selector, root = document) => root.querySelector(selector);
const $$ = (selector, root = document) => [...root.querySelectorAll(selector)];
const esc = value => String(value ?? '').replace(/[&<>"']/g, char => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[char]));
const dinheiro = value => new Intl.NumberFormat('pt-BR', {style:'currency', currency:'BRL'}).format(value || 0);
const quantidade = value => new Intl.NumberFormat('pt-BR', {maximumFractionDigits:3}).format(value || 0);
const data = value => value ? new Intl.DateTimeFormat('pt-BR', {dateStyle:'short', timeStyle:'short'}).format(new Date(value)) : '—';
const dataCurta = value => value ? new Intl.DateTimeFormat('pt-BR', {dateStyle:'short'}).format(new Date(value + 'T12:00:00')) : '—';
const unidades = {UNIDADE:'un', QUILOGRAMA:'kg', METRO:'m', LITRO:'L'};
const categorias = {MATERIA_PRIMA:'Matéria-prima', COMPONENTE:'Componente', CONSUMIVEL:'Consumível', FERRAMENTA_EQUIPAMENTO:'Ferramenta / equipamento'};
const tipos = {ENTRADA:'Entrada', SAIDA:'Saída', DEVOLUCAO:'Devolução', AJUSTE_ENTRADA:'Ajuste de entrada', AJUSTE_SAIDA:'Ajuste de saída'};
const situacoes = {DISPONIVEL:'Disponível', EM_INSPECAO:'Em inspeção', INATIVO:'Inativo'};
const saida = tipo => tipo === 'SAIDA' || tipo === 'AJUSTE_SAIDA';
const caminhosIcones = {
  painel:'M3 3h7v7H3z M14 3h7v7h-7z M3 14h7v7H3z M14 14h7v7h-7z',
  material:'m12 3 9 5-9 5-9-5 9-5Z M3 8v9l9 5 9-5V8 M12 13v9 M7.5 5.5l9 5',
  pessoas:'M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2 M16 3a4 4 0 0 1 0 8 M22 21v-2a4 4 0 0 0-3-3.87 M13 7a4 4 0 1 1-8 0 4 4 0 0 1 8 0',
  movimento:'M4 7h16 M16 3l4 4-4 4 M20 17H4 M8 13l-4 4 4 4',
  sino:'M18 8a6 6 0 0 0-12 0c0 7-3 7-3 9h18c0-2-3-2-3-9 M10 21h4',
  atualizar:'M20 7v5h-5 M4 17v-5h5 M6 7a7 7 0 0 1 12-2l2 2 M4 17l2 2a7 7 0 0 0 12-2',
  menu:'M4 6h16 M4 12h16 M4 18h16',
  fechar:'m6 6 12 12 M18 6 6 18',
  mais:'M12 5v14 M5 12h14',
  busca:'M21 21l-5-5 M18 10a8 8 0 1 1-16 0 8 8 0 0 1 16 0',
  editar:'m15 5 4 4 M4 20l4-1L20 7a2.83 2.83 0 0 0-4-4L4 15l-1 6Z',
  historico:'M3 11a9 9 0 1 1 2 7 M3 4v7h7 M12 7v5l3 2',
  excluir:'M3 6h18 M9 6V3h6v3 M5 6l1 15h12l1-15 M10 10v7 M14 10v7',
  status:'M12 2v10 M6 5a9 9 0 1 0 12 0',
  alerta:'m12 3 10 18H2L12 3Z M12 9v5 M12 17v.1',
  ok:'m5 12 4 4L19 6',
  valor:'M12 3v18 M17 6H9a3 3 0 0 0 0 6h6a3 3 0 0 1 0 6H6',
  entrada:'M12 3v12 M7 10l5 5 5-5 M4 16v5h16v-5',
  sair:'M9 3H4v18h5 M10 12h12 M17 7l5 5-5 5',
};
const icon = name => `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.65" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="${caminhosIcones[name] || caminhosIcones.material}"/></svg>`;
$$('[data-icon]').forEach(element => { element.innerHTML = icon(element.dataset.icon); });

const base = new URL('api/', document.baseURI);
const estado = {rota:'painel', pagina:0, tamanho:10, busca:'', filtroMaterial:'', filtroFuncionario:'', materiais:[], funcionarios:[], registros:[], painel:null, alertas:[], totalAlertas:0, carregando:false, versao:0, irParaUltima:false};
let salvando = false;
let editorAtual = null;
let acaoConfirmada = null;
let assinaturas = new Map();
let alertasInicializados = false;
let sequenciaAlertas = 0;

async function api(caminho, {metodo = 'GET', corpo, signal} = {}) {
  let response;
  try {
    response = await fetch(new URL(caminho, base), {
      method:metodo, signal, cache:'no-store',
      headers:corpo === undefined ? {'Accept':'application/json'} : {'Accept':'application/json', 'Content-Type':'application/json'},
      body:corpo === undefined ? undefined : typeof corpo === 'string' ? corpo : JSON.stringify(corpo),
    });
  } catch (error) {
    if (error.name === 'AbortError') throw error;
    throw new Error('Não foi possível conectar à aplicação. Confira se o servidor está funcionando.');
  }
  const content = response.status === 204 ? null : await response.json().catch(() => null);
  if (!response.ok) {
    const error = new Error(content?.mensagem || `Não foi possível concluir a operação (HTTP ${response.status}).`);
    error.campos = content?.campos || [];
    error.status = response.status;
    throw error;
  }
  return {dados:content, total:Number(response.headers.get('X-Total-Registros') || 0), paginas:Number(response.headers.get('X-Total-Paginas') || 0)};
}

async function todos(recurso) {
  const itens = [];
  let pagina = 0;
  let resposta;
  do {
    resposta = await api(`${recurso}?pagina=${pagina}&tamanho=100`);
    itens.push(...resposta.dados);
    pagina++;
  } while (pagina < resposta.paginas);
  return itens;
}

async function catalogos() {
  const [materiais, funcionarios] = await Promise.all([todos('materiais'), todos('funcionarios')]);
  estado.materiais = materiais;
  estado.funcionarios = funcionarios;
}

function toast(mensagem, tipo = 'success') {
  const elemento = document.createElement('div');
  elemento.className = `toast ${tipo}`;
  elemento.innerHTML = `${icon(tipo === 'success' ? 'ok' : 'alerta')}<span>${esc(mensagem)}</span><button aria-label="Dispensar aviso">${icon('fechar')}</button>`;
  $('button', elemento).addEventListener('click', () => elemento.remove());
  $('#toasts').append(elemento);
  setTimeout(() => elemento.remove(), tipo === 'error' ? 10000 : 6500);
}

function erroConexao(error) {
  $('#aviso-conexao').textContent = error.message;
  $('#aviso-conexao').hidden = false;
  $('#sincronizacao').textContent = 'Sem atualização';
}

function badge(texto, cor = 'gray') { return `<span class="badge ${cor}">${esc(texto)}</span>`; }
function badgeMaterial(material) {
  return badge(situacoes[material.status], material.status === 'DISPONIVEL' ? 'green' : material.status === 'EM_INSPECAO' ? 'amber' : 'gray');
}
function vazio(titulo, texto, acao = '') { return `<div class="list-empty">${icon('material')}<h3>${esc(titulo)}</h3><p>${esc(texto)}</p>${acao}</div>`; }
function botao(acao, texto, icone = 'mais', classe = 'primary', atributos = '') { return `<button class="button ${classe}" data-action="${acao}" ${atributos}>${icon(icone)}${esc(texto)}</button>`; }
function acaoLinha(acao, titulo, id, icone) { return `<button class="icon-button" data-action="${acao}" data-id="${id}" aria-label="${esc(titulo)}" title="${esc(titulo)}">${icon(icone)}</button>`; }
function nomeMaterial(id) { return estado.materiais.find(item => item.id === id)?.nome || `Material #${id}`; }
function nomeFuncionario(id) { return estado.funcionarios.find(item => item.id === id)?.nome || `Funcionário #${id}`; }
function unidadeMaterial(id) { return unidades[estado.materiais.find(item => item.id === id)?.unidadeMedida] || ''; }

function navegacao() {
  if (location.hash === '#conteudo') { $('#conteudo').focus(); return; }
  clearTimeout(esperaBusca);
  const [rota, consulta = ''] = (location.hash.slice(1) || 'painel').split('?',2);
  const parametros = new URLSearchParams(consulta);
  estado.rota = ['painel','materiais','funcionarios','movimentacoes','alertas'].includes(rota) ? rota : 'painel';
  estado.pagina = 0;
  estado.busca = '';
  estado.filtroMaterial = parametros.get('material') || '';
  estado.filtroFuncionario = estado.filtroMaterial ? '' : parametros.get('funcionario') || '';
  $$('nav [data-route]').forEach(link => {
    if (link.dataset.route === estado.rota) link.setAttribute('aria-current', 'page');
    else link.removeAttribute('aria-current');
  });
  menu(false);
  carregarTela();
}

function menu(aberto) {
  const movel = matchMedia('(max-width:760px)').matches;
  const restaurarFoco = movel && !aberto && $('#sidebar').contains(document.activeElement);
  $('.workspace').inert = movel && aberto;
  $('#sidebar').inert = movel && !aberto;
  $('#sidebar').classList.toggle('open', aberto);
  $('#nav-backdrop').hidden = !aberto;
  $('#abrir-menu').setAttribute('aria-expanded', String(aberto));
  if (movel && aberto) $('.brand').focus();
  if (restaurarFoco) $('#abrir-menu').focus();
}

function cabecalho() {
  const titulos = {painel:'Visão geral', materiais:'Materiais', funcionarios:'Funcionários', movimentacoes:'Movimentações', alertas:'Alertas de estoque'};
  const descricoes = {painel:'Tudo o que você precisa para acompanhar a operação.', materiais:'Organize os materiais e acompanhe a disponibilidade do estoque.', funcionarios:'Gerencie os responsáveis por cada movimentação.', movimentacoes:'Acompanhe entradas, saídas e o histórico do seu estoque.', alertas:'Identifique os materiais que precisam de reposição.'};
  $('#breadcrumb-atual').textContent = titulos[estado.rota];
  document.title = `${titulos[estado.rota]} · MetalStock`;
  const acoes = estado.rota === 'materiais' ? botao('novo-material','Novo material') : estado.rota === 'funcionarios' ? botao('novo-funcionario','Novo funcionário') : estado.rota === 'alertas' ? botao('notificacoes',notificacoesAtivas() ? 'Desativar notificações' : 'Ativar notificações','sino','secondary') : botao('nova-movimentacao','Nova movimentação');
  $('#page-heading').innerHTML = `<div><h1>${titulos[estado.rota]}</h1><p>${descricoes[estado.rota]}</p></div><div class="heading-actions">${acoes}</div>`;
}

async function atualizarAlertas(notificar = true) {
  const versao = ++sequenciaAlertas;
  const [resumo, alertas] = await Promise.all([api('painel'), todos('alertas/estoque')]);
  if (versao !== sequenciaAlertas) return;
  estado.painel = resumo.dados;
  estado.alertas = alertas;
  estado.totalAlertas = resumo.dados.alertasEstoque;
  for (const id of ['nav-alertas', 'bell-count']) {
    const elemento = $('#' + id);
    elemento.textContent = estado.totalAlertas > 99 ? '99+' : estado.totalAlertas;
    elemento.hidden = !estado.totalAlertas;
  }
  const novas = alertas.filter(item => assinaturas.get(item.materialId) !== `${item.quantidadeEstoque}/${item.estoqueMinimo}`);
  if (notificar && alertasInicializados && novas.length) {
    const texto = novas.length === 1 ? `${novas[0].nome}: estoque abaixo do mínimo.` : `${novas.length} materiais têm novos avisos de estoque.`;
    toast(texto, 'warning');
    if (notificacoesAtivas()) {
      try { const aviso = new Notification('MetalStock · Reposição de estoque', {body:texto, tag:'metalstock-estoque'}); aviso.onclick = () => { window.focus(); location.hash = 'alertas'; aviso.close(); }; } catch {}
    }
  }
  assinaturas = new Map(alertas.map(item => [item.materialId, `${item.quantidadeEstoque}/${item.estoqueMinimo}`]));
  alertasInicializados = true;
  $('#sincronizacao').textContent = `Atualizado às ${new Date().toLocaleTimeString('pt-BR', {hour:'2-digit', minute:'2-digit'})}`;
  $('#aviso-conexao').hidden = true;
}

function notificacoesAtivas() {
  try { return 'Notification' in window && Notification.permission === 'granted' && localStorage.getItem('metalstock.notificacoes') === 'sim'; } catch { return false; }
}

async function ativarNotificacoes() {
  if (!('Notification' in window)) return toast('Este navegador não oferece notificações. Os avisos continuam disponíveis no painel.', 'warning');
  if (notificacoesAtivas()) {
    try { localStorage.removeItem('metalstock.notificacoes'); } catch {}
    cabecalho();
    return toast('Notificações do navegador desativadas. Os alertas do painel continuam ativos.');
  }
  try {
    const permissao = await Notification.requestPermission();
    if (permissao === 'granted') {
      localStorage.setItem('metalstock.notificacoes','sim');
      cabecalho();
      toast('Notificações ativadas enquanto esta aplicação estiver aberta.');
    } else toast('Permissão não concedida. Você continuará vendo os alertas na aplicação.', 'warning');
  } catch { toast('Não foi possível ativar as notificações neste navegador. Os alertas da aplicação continuam ativos.', 'warning'); }
}

async function carregarTela({silencioso = false} = {}) {
  const versao = ++estado.versao;
  const rota = estado.rota;
  estado.carregando = true;
  if (!silencioso) {
    cabecalho();
    $('#tela').setAttribute('aria-busy','true');
    $('#tela').innerHTML = '<div class="loading-state"><span class="spinner"></span>Carregando dados…</div>';
  }
  try {
    if (rota === 'painel') {
      if (!estado.painel) await atualizarAlertas(false);
      const recentes = await api('movimentacoes?pagina=0&tamanho=5');
      const ultima = recentes.paginas > 1 ? await api(`movimentacoes?pagina=${recentes.paginas - 1}&tamanho=5`) : recentes;
      const penultima = recentes.paginas > 1 && ultima.dados.length < 5 ? await api(`movimentacoes?pagina=${recentes.paginas - 2}&tamanho=5`) : {dados:[]};
      if (versao !== estado.versao) return;
      renderPainel([...penultima.dados,...ultima.dados].slice(-5).reverse());
    } else {
      let caminho = rota;
      const params = new URLSearchParams({pagina:estado.pagina, tamanho:estado.tamanho});
      if (rota === 'materiais' && estado.busca) { caminho = 'materiais/busca'; params.set('nome', estado.busca); }
      if (rota === 'movimentacoes' && estado.filtroMaterial) caminho = `materiais/${encodeURIComponent(estado.filtroMaterial)}/movimentacoes`;
      if (rota === 'movimentacoes' && estado.filtroFuncionario) caminho = `funcionarios/${encodeURIComponent(estado.filtroFuncionario)}/movimentacoes`;
      if (rota === 'alertas') caminho = 'alertas/estoque';
      const resposta = await api(`${caminho}?${params}`);
      if (versao !== estado.versao) return;
      if (estado.irParaUltima) {
        estado.irParaUltima = false;
        const ultima = Math.max(0,resposta.paginas - 1);
        if (estado.pagina !== ultima) { estado.pagina = ultima; return carregarTela({silencioso}); }
      }
      if (estado.pagina > 0 && estado.pagina >= Math.max(1,resposta.paginas)) { estado.pagina = Math.max(0,resposta.paginas - 1); return carregarTela({silencioso}); }
      estado.registros = resposta.dados;
      const corpo = rota === 'materiais' ? renderMateriais(resposta.dados) : rota === 'funcionarios' ? renderFuncionarios(resposta.dados) : rota === 'movimentacoes' ? renderMovimentacoes(resposta.dados) : renderAlertas(resposta.dados);
      $('#tela').innerHTML = `${rota === 'alertas' ? `<div class="alert-intro">${icon('alerta')}<div><strong>Monitoramento automático de estoque</strong><p>Materiais ativos são verificados a cada 15 segundos e após alterações. Estoque zerado tem prioridade. Ao repor até o mínimo, o alerta desaparece.</p></div></div>` : ''}<section class="panel" aria-label="${rota}">${toolbar(rota)}${corpo}${paginacao(resposta)}</section>`;
      $('#busca-material')?.addEventListener('input', buscarComEspera);
    }
    $('#tela').setAttribute('aria-busy','false');
    $('#aviso-conexao').hidden = true;
  } catch (error) {
    if (versao !== estado.versao) return;
    erroConexao(error);
    if (!silencioso) $('#tela').innerHTML = vazio('Não foi possível carregar os dados', 'Tente atualizar a página ou confira a conexão com o servidor.', botao('recarregar','Tentar novamente','atualizar','secondary'));
    $('#tela').setAttribute('aria-busy','false');
  } finally { if (versao === estado.versao) estado.carregando = false; }
}

let esperaBusca;
function buscarComEspera(event) {
  clearTimeout(esperaBusca);
  const texto = event.target.value;
  esperaBusca = setTimeout(async () => {
    estado.busca = texto.trim(); estado.pagina = 0;
    await carregarTela({silencioso:true});
    const campo = $('#busca-material');
    if (campo && document.activeElement === document.body) { campo.focus(); campo.setSelectionRange(texto.length, texto.length); }
  }, 350);
}

function toolbar(rota) {
  if (rota === 'materiais') return `<div class="toolbar"><label class="search-field">${icon('busca')}<input id="busca-material" type="search" value="${esc(estado.busca)}" placeholder="Buscar material pelo nome…" aria-label="Buscar material pelo nome"></label><span class="toolbar-note">Saldo alterado por movimentações</span></div>`;
  if (rota === 'movimentacoes') return `<div class="toolbar"><div class="filter-group"><label><span class="sr-only">Filtrar por material</span><select id="filtro-material" aria-label="Filtrar por material"><option value="">Todos os materiais</option>${opcoesCatalogo(estado.materiais, estado.filtroMaterial)}</select></label><label><span class="sr-only">Filtrar por funcionário</span><select id="filtro-funcionario" aria-label="Filtrar por funcionário"><option value="">Todos os funcionários</option>${opcoesCatalogo(estado.funcionarios, estado.filtroFuncionario)}</select></label></div><span class="toolbar-note">Histórico preservado, inclusive cancelamentos</span></div>`;
  if (rota === 'alertas') return `<div class="panel-heading"><div><h2>Materiais abaixo do mínimo</h2><p>Atualização automática com base no saldo atual</p></div>${badge(`${estado.totalAlertas} ${estado.totalAlertas === 1 ? 'alerta' : 'alertas'}`, estado.totalAlertas ? 'orange' : 'green')}</div>`;
  return `<div class="toolbar"><span class="toolbar-note">Cadastro dos responsáveis pela operação</span><span class="toolbar-note">E-mail e matrícula únicos</span></div>`;
}

function paginacao(resposta) {
  const inicio = resposta.total ? estado.pagina * estado.tamanho + 1 : 0;
  const fim = Math.min((estado.pagina + 1) * estado.tamanho, resposta.total);
  return `<div class="panel-footer"><span>${inicio}–${fim} de ${resposta.total} registros</span><div class="pagination"><button class="button secondary" data-action="pagina-anterior" ${estado.pagina === 0 ? 'disabled' : ''}>Anterior</button><span class="page-number">${estado.pagina + 1} de ${Math.max(1,resposta.paginas)}</span><button class="button secondary" data-action="pagina-proxima" ${estado.pagina + 1 >= resposta.paginas ? 'disabled' : ''}>Próxima</button></div></div>`;
}

function renderMateriais(itens) {
  if (!itens.length) return vazio(estado.busca ? 'Nenhum material encontrado' : 'Seu estoque começa aqui', estado.busca ? 'Experimente outro trecho do nome.' : 'Cadastre seu primeiro material para começar a movimentar o estoque.', estado.busca ? '' : botao('novo-material','Cadastrar material'));
  return `<div class="table-scroll" tabindex="0" role="region" aria-label="Tabela de registros"><table><thead><tr><th>Material</th><th>Categoria</th><th>Estoque atual</th><th>Custo unitário</th><th>Situação</th><th class="action-cell">Ações</th></tr></thead><tbody>${itens.map(item => `<tr><td><div class="material-cell"><span class="material-avatar">${icon('material')}</span><div><span class="cell-main">${esc(item.nome)}</span><span class="cell-sub">${esc(item.codigo)} · ${esc(item.localizacao)}</span></div></div></td><td>${esc(categorias[item.categoria])}</td><td><span class="numeric ${item.estoqueAbaixoMinimo ? 'balance-low' : ''}">${quantidade(item.quantidadeEstoque)} ${esc(unidades[item.unidadeMedida])}</span><span class="cell-sub">Mínimo: ${quantidade(item.estoqueMinimo)} ${esc(unidades[item.unidadeMedida])}</span></td><td><span class="numeric">${dinheiro(item.custoUnitario)}</span>${item.avisos.length ? `<span class="cell-sub">${esc(item.avisos.join(' '))}</span>` : ''}</td><td>${badgeMaterial(item)}</td><td><div class="row-actions">${acaoLinha('editar-material',`Editar ${item.nome}`,item.id,'editar')}${acaoLinha('historico-material',`Histórico de ${item.nome}`,item.id,'historico')}${acaoLinha('status-material',`Alterar situação de ${item.nome}`,item.id,'status')}${acaoLinha('excluir-material',`Excluir ${item.nome}`,item.id,'excluir')}</div></td></tr>`).join('')}</tbody></table></div>`;
}

function renderFuncionarios(itens) {
  if (!itens.length) return vazio('Nenhum funcionário cadastrado', 'Cadastre quem será responsável pelas movimentações.', botao('novo-funcionario','Cadastrar funcionário'));
  return `<div class="table-scroll" tabindex="0" role="region" aria-label="Tabela de registros"><table><thead><tr><th>Funcionário</th><th>Matrícula</th><th>Setor / cargo</th><th>Cadastro</th><th>Situação</th><th class="action-cell">Ações</th></tr></thead><tbody>${itens.map(item => `<tr><td><span class="cell-main">${esc(item.nome)}</span><span class="cell-sub">${esc(item.email)}</span></td><td><code>${esc(item.matricula)}</code></td><td>${esc(item.setor)}<span class="cell-sub">${esc(item.cargo)}</span></td><td>${dataCurta(item.dataCadastro)}</td><td>${badge(item.ativo ? 'Ativo' : 'Inativo',item.ativo ? 'green' : 'gray')}</td><td><div class="row-actions">${acaoLinha('editar-funcionario',`Editar ${item.nome}`,item.id,'editar')}${acaoLinha('historico-funcionario',`Histórico de ${item.nome}`,item.id,'historico')}${acaoLinha('status-funcionario',`${item.ativo ? 'Inativar' : 'Ativar'} ${item.nome}`,item.id,'status')}${acaoLinha('excluir-funcionario',`Excluir ${item.nome}`,item.id,'excluir')}</div></td></tr>`).join('')}</tbody></table></div>`;
}

function renderMovimentacoes(itens, compacto = false) {
  if (!itens.length) return vazio('Nenhuma movimentação por aqui', 'Registre uma entrada para dar início ao histórico.', botao('nova-movimentacao','Registrar movimentação'));
  return `<div class="table-scroll" tabindex="0" role="region" aria-label="Tabela de registros"><table><thead><tr><th>Material / tipo</th><th>Quantidade</th>${compacto ? '' : '<th>Responsável</th><th>Valor total</th>'}<th>Data</th>${compacto ? '' : '<th>Situação</th><th class="action-cell">Ações</th>'}</tr></thead><tbody>${itens.map(item => `<tr><td><span class="cell-main">${esc(nomeMaterial(item.materialId))}</span><span class="cell-sub">${badge(tipos[item.tipo], item.status === 'CANCELADA' ? 'gray' : saida(item.tipo) ? 'orange' : 'green')}${compacto && item.status === 'CANCELADA' ? ' · Cancelada' : ''}</span></td><td class="numeric ${item.status === 'CANCELADA' ? '' : saida(item.tipo) ? 'quantity-negative' : 'quantity-positive'}">${saida(item.tipo) ? '−' : '+'}${quantidade(item.quantidade)} ${esc(unidadeMaterial(item.materialId))}</td>${compacto ? '' : `<td>${esc(nomeFuncionario(item.funcionarioId))}</td><td class="numeric">${dinheiro(item.valorTotal)}<span class="cell-sub">Saldo histórico: ${quantidade(item.saldoAposMovimentacao)}</span></td>`}<td>${data(item.dataMovimentacao)}${!compacto && item.dataCancelamento ? `<span class="cell-sub">Cancelada em ${data(item.dataCancelamento)}</span>` : ''}</td>${compacto ? '' : `<td>${badge(item.status === 'CANCELADA' ? 'Cancelada' : 'Efetivada',item.status === 'CANCELADA' ? 'gray' : 'green')}</td><td><div class="row-actions">${item.status === 'CANCELADA' ? '<span class="cell-sub">Histórico preservado</span>' : acaoLinha('cancelar-movimentacao',`Cancelar movimentação #${item.id}`,item.id,'historico')}</div></td>`}</tr>`).join('')}</tbody></table></div>`;
}

function renderAlertas(itens) {
  if (!itens.length) return vazio('Estoque dentro dos limites', 'Nenhum material ativo está abaixo do estoque mínimo. O monitoramento continua automaticamente.');
  return `<div class="alerts-grid">${itens.map(item => `<article class="alert-card"><div class="alert-card-header"><span class="alert-icon ${item.nivel === 'CRITICO' ? 'critical' : ''}">${icon('alerta')}</span>${badge(item.nivel === 'CRITICO' ? 'Estoque zerado' : 'Abaixo do mínimo',item.nivel === 'CRITICO' ? 'red' : 'amber')}</div><h3>${esc(item.nome)}</h3><span class="cell-sub">${esc(item.codigo)} · ${esc(item.localizacao)}</span><dl class="alert-details"><div><dt>Saldo atual</dt><dd class="balance-low">${quantidade(item.quantidadeEstoque)} ${esc(unidades[item.unidadeMedida])}</dd></div><div><dt>Estoque mínimo</dt><dd>${quantidade(item.estoqueMinimo)} ${esc(unidades[item.unidadeMedida])}</dd></div></dl><p class="cell-sub">Reposição até o mínimo: ${quantidade(item.quantidadeReposicao)} ${esc(unidades[item.unidadeMedida])}</p><div style="margin-top:18px">${botao('repor-estoque','Registrar entrada','entrada','secondary',`data-id="${item.materialId}"`)}</div></article>`).join('')}</div>`;
}

function renderPainel(recentes) {
  const p = estado.painel;
  const stat = (titulo, valor, nota, icone, classe = '') => `<article class="stat ${classe}"><div class="stat-heading"><span>${titulo}</span><span class="stat-icon">${icon(icone)}</span></div><div class="stat-value ${icone === 'valor' ? 'money' : ''}">${valor}</div><div class="stat-note">${nota}</div></article>`;
  $('#tela').innerHTML = `<section class="stats" aria-label="Indicadores do estoque">${stat('Materiais cadastrados',quantidade(p.materiais),'Itens no inventário','material')}${stat('Valor em estoque',dinheiro(p.valorEstoque),'Saldo × custo unitário atual','valor')}${stat('Movimentações',quantidade(p.movimentacoesEfetivadas),'Operações efetivadas','movimento')}${stat('Precisam de reposição',quantidade(p.alertasEstoque),p.alertasEstoque ? 'Materiais ativos abaixo do mínimo' : 'Todos os materiais dentro do mínimo','alerta','alert-stat')}</section><div class="dashboard-grid"><section class="panel"><div class="panel-heading"><div><h2>Últimas movimentações</h2><p>Entradas e saídas mais recentes</p></div><a class="text-button" href="#movimentacoes">Ver histórico</a></div>${renderMovimentacoes(recentes,true)}<div class="panel-footer"><span>Os registros cancelados permanecem no histórico.</span></div></section><section class="panel"><div class="panel-heading"><div><h2>Atenção ao estoque</h2><p>Priorize os materiais abaixo do mínimo</p></div>${badge(p.alertasEstoque,p.alertasEstoque ? 'orange' : 'green')}</div>${estado.alertas.length ? `<div class="alert-list">${estado.alertas.slice(0,3).map(item => `<article class="alert-item"><span class="alert-icon ${item.nivel === 'CRITICO' ? 'critical' : ''}">${icon('alerta')}</span><div><h3>${esc(item.nome)}</h3><p>${esc(item.codigo)} · ${esc(item.localizacao)}</p><div class="alert-balance"><strong>${quantidade(item.quantidadeEstoque)} ${esc(unidades[item.unidadeMedida])}</strong><span>de ${quantidade(item.estoqueMinimo)} ${esc(unidades[item.unidadeMedida])} mínimos</span></div><div class="stock-meter"><span style="width:${Math.max(0,Math.min(100,item.quantidadeEstoque / item.estoqueMinimo * 100))}%"></span></div><button class="text-button" data-action="repor-estoque" data-id="${item.materialId}">Registrar reposição</button></div></article>`).join('')}</div>` : vazio('Tudo em dia', 'Nenhum material ativo precisa de reposição.')}<div class="panel-footer"><a class="text-button" href="#alertas">Ver todos os alertas</a><span>A cada 15 segundos</span></div></section></div><div class="dashboard-bottom"><section class="panel info-panel"><span class="info-symbol">${icon('pessoas')}</span><div><h3>${p.funcionariosAtivos} ${p.funcionariosAtivos === 1 ? 'funcionário ativo' : 'funcionários ativos'}</h3><p>Responsáveis disponíveis para registrar entradas, saídas e ajustes. <a href="#funcionarios">Gerenciar equipe</a></p></div></section><section class="panel info-panel"><span class="info-symbol">${icon('material')}</span><div><h3>${p.materiaisEmInspecao} ${p.materiaisEmInspecao === 1 ? 'material em inspeção' : 'materiais em inspeção'}</h3><p>As retiradas ficam bloqueadas até a liberação do material. <a href="#materiais">Consultar materiais</a></p></div></section></div>`;
}

function opcoes(valores, atual = '') { return Object.entries(valores).map(([valor, nome]) => `<option value="${valor}" ${String(atual) === valor ? 'selected' : ''}>${esc(nome)}</option>`).join(''); }
function opcoesCatalogo(itens, atual) { return itens.map(item => `<option value="${item.id}" ${String(atual) === String(item.id) ? 'selected' : ''}>${esc(item.codigo || item.matricula)} · ${esc(item.nome)}</option>`).join(''); }
function campo(nome, label, {valor = '', tipo = 'text', max = '', step = '', min = '', full = false, ajuda = '', required = true, options = null} = {}) {
  const atributos = `${required ? 'required' : ''} ${max ? `maxlength="${max}"` : ''} ${step ? `step="${step}"` : ''} ${min !== '' ? `min="${min}"` : ''} aria-describedby="erro-${nome}${ajuda ? ' ajuda-' + nome : ''}"`;
  const input = options !== null ? `<select id="campo-${nome}" name="${nome}" ${atributos}>${options}</select>` : tipo === 'textarea' ? `<textarea id="campo-${nome}" name="${nome}" ${atributos}>${esc(valor)}</textarea>` : `<input id="campo-${nome}" name="${nome}" type="${tipo}" value="${esc(valor)}" ${atributos}>`;
  return `<div class="field ${full ? 'full' : ''}"><label for="campo-${nome}">${esc(label)}${required ? ' *' : ''}</label>${input}${ajuda ? `<small id="ajuda-${nome}">${esc(ajuda)}</small>` : ''}<small id="erro-${nome}" data-erro="${nome}" class="field-error"></small></div>`;
}

function abrirEditor(contexto, titulo, campos, configuracao) {
  editorAtual = configuracao;
  $('#form-editor').reset();
  $('#editor-contexto').textContent = contexto;
  $('#editor-titulo').textContent = titulo;
  $('#editor-campos').innerHTML = campos;
  $('#editor-erro').hidden = true;
  $('#salvar-editor').textContent = configuracao.rotulo || 'Salvar';
  $('#editor').showModal();
}

async function editarMaterial(id) {
  const item = id ? (await api(`materiais/${id}`)).dados : {};
  const campos = campo('codigo','Código',{valor:item.codigo,max:50}) + campo('nome','Nome do material',{valor:item.nome,max:150}) + campo('categoria','Categoria',{options:opcoes(categorias,item.categoria)}) + campo('unidadeMedida','Unidade de medida',{options:opcoes({UNIDADE:'Unidade (un)',QUILOGRAMA:'Quilograma (kg)',METRO:'Metro (m)',LITRO:'Litro (L)'},item.unidadeMedida)}) + campo('estoqueMinimo','Estoque mínimo',{valor:item.estoqueMinimo ?? 0,tipo:'number',min:'0',step:'0.001'}) + campo('custoUnitario','Custo unitário (R$)',{valor:item.custoUnitario ?? 0,tipo:'number',min:'0',step:'0.01'}) + campo('localizacao','Localização',{valor:item.localizacao,max:150,full:true}) + campo('descricao','Descrição',{valor:item.descricao,tipo:'textarea',max:1000,full:true,required:false}) + '<div class="form-note">O saldo é calculado pelas movimentações. A unidade de medida só pode ser alterada antes de existir histórico. Quantidades em unidade devem ser inteiras.</div>';
  abrirEditor('Materiais',id ? 'Editar material' : 'Novo material', campos, {recurso:id ? `materiais/${id}` : 'materiais',metodo:id ? 'PUT' : 'POST',sucesso:id ? 'Material atualizado.' : 'Material cadastrado.'});
}

async function editarFuncionario(id) {
  const item = id ? (await api(`funcionarios/${id}`)).dados : {};
  const campos = campo('nome','Nome completo',{valor:item.nome,max:150,full:true}) + campo('email','E-mail',{valor:item.email,tipo:'email',max:254,full:true}) + campo('matricula','Matrícula',{valor:item.matricula,max:50}) + campo('setor','Setor',{valor:item.setor,max:100}) + campo('cargo','Cargo',{valor:item.cargo,max:100,full:true}) + '<div class="form-note">A data de cadastro é gerada automaticamente. O funcionário é cadastrado como ativo.</div>';
  abrirEditor('Funcionários',id ? 'Editar funcionário' : 'Novo funcionário',campos,{recurso:id ? `funcionarios/${id}` : 'funcionarios',metodo:id ? 'PUT' : 'POST',sucesso:id ? 'Funcionário atualizado.' : 'Funcionário cadastrado.'});
}

async function novaMovimentacao(id = '') {
  await catalogos();
  const materiais = estado.materiais.filter(item => item.status !== 'INATIVO');
  const funcionarios = estado.funcionarios.filter(item => item.ativo);
  if (!materiais.length || !funcionarios.length) return toast('Cadastre pelo menos um material disponível e um funcionário ativo para movimentar o estoque.', 'warning');
  const campos = campo('materialId','Material',{options:'<option value="">Selecione o material</option>' + opcoesCatalogo(materiais,id),full:true}) + campo('funcionarioId','Funcionário responsável',{options:'<option value="">Selecione o responsável</option>' + opcoesCatalogo(funcionarios,''),full:true}) + campo('tipo','Tipo de movimentação',{options:opcoes(tipos,'ENTRADA')}) + campo('quantidade','Quantidade',{tipo:'number',step:'0.001',min:'0.001',valor:''}) + '<div class="form-note" id="preview-movimentacao">Selecione um material para consultar o saldo e o custo atual. Data, valor total e saldo resultante são calculados pelo servidor.</div>';
  abrirEditor('Estoque','Nova movimentação',campos,{recurso:'movimentacoes',metodo:'POST',sucesso:'Movimentação registrada.',rotulo:'Registrar movimentação'});
  atualizarPreview();
}

function atualizarPreview() {
  if (!$('#preview-movimentacao')) return;
  const item = estado.materiais.find(item => String(item.id) === $('#campo-materialId')?.value);
  if (!item) return;
  const q = Number($('#campo-quantidade').value || 0);
  const tipo = $('#campo-tipo').value;
  $('#campo-quantidade').step = item.unidadeMedida === 'UNIDADE' ? '1' : '0.001';
  $('#campo-quantidade').min = item.unidadeMedida === 'UNIDADE' ? '1' : '0.001';
  $('#preview-movimentacao').innerHTML = `<strong>${esc(item.nome)}</strong><br>Saldo atual: ${quantidade(item.quantidadeEstoque)} ${esc(unidades[item.unidadeMedida])} · Custo: ${dinheiro(item.custoUnitario)}<br>Valor estimado: ${dinheiro(q * item.custoUnitario)} · Saldo estimado: ${quantidade(item.quantidadeEstoque + (saida(tipo) ? -q : q))} ${esc(unidades[item.unidadeMedida])}${item.status === 'EM_INSPECAO' ? '<br><strong>Em inspeção: retiradas bloqueadas.</strong>' : ''}<br>Os valores definitivos serão calculados pelo servidor.`;
}

async function statusMaterial(id) {
  const item = (await api(`materiais/${id}`)).dados;
  abrirEditor('Disponibilidade','Alterar situação do material', campo('status','Situação',{options:opcoes(situacoes,item.status),full:true}) + `<div class="form-note">${esc(item.nome)}. A inspeção bloqueia retiradas; a inatividade bloqueia novas movimentações. O saldo permanece inalterado.</div>`,{recurso:`materiais/${id}/status`,metodo:'PATCH',sucesso:'Situação do material atualizada.'});
}

function confirmar(titulo, texto, acao, rotulo = 'Confirmar') {
  $('#confirmacao-titulo').textContent = titulo;
  $('#confirmacao-texto').textContent = texto;
  $('#confirmacao-erro').hidden = true;
  $('#confirmar-operacao').textContent = rotulo;
  acaoConfirmada = acao;
  $('#confirmacao').showModal();
}

function corpoFormulario(form) {
  const numeros = new Set(['estoqueMinimo','custoUnitario','quantidade','materialId','funcionarioId']);
  const pares = [...new FormData(form)].map(([chave, valor]) => {
    if (numeros.has(chave)) {
      if (!/^\d+(\.\d+)?$/.test(valor)) throw new Error('Confira os campos numéricos informados.');
      return `${JSON.stringify(chave)}:${valor.replace(/^0+(?=\d)/,'')}`;
    }
    return `${JSON.stringify(chave)}:${JSON.stringify(valor.trim())}`;
  });
  return '{' + pares.join(',') + '}';
}

async function aposAlteracao(mensagem) {
  toast(mensagem);
  await catalogos();
  await atualizarAlertas();
  await carregarTela({silencioso:true});
}

$('#form-editor').addEventListener('submit', async event => {
  event.preventDefault();
  if (salvando) return;
  salvando = true;
  $('#salvar-editor').disabled = true;
  $('#editor-erro').hidden = true;
  $$('[data-erro]').forEach(item => { item.textContent = ''; });
  $$('[aria-invalid]', $('#form-editor')).forEach(item => item.removeAttribute('aria-invalid'));
  let sucesso = false;
  try {
    await api(editorAtual.recurso,{metodo:editorAtual.metodo,corpo:corpoFormulario(event.target)});
    if (editorAtual.metodo === 'POST' && editorAtual.recurso === estado.rota) {
      estado.irParaUltima = true;
      estado.busca = '';
      if (estado.rota === 'movimentacoes') {
        estado.filtroMaterial = '';
        estado.filtroFuncionario = '';
        history.replaceState(null,'','#movimentacoes');
      }
    }
    sucesso = true;
    $('#editor').close();
    await aposAlteracao(editorAtual.sucesso);
  } catch (error) {
    if (sucesso) { erroConexao(error); return; }
    $('#editor-erro').textContent = error.message;
    $('#editor-erro').hidden = false;
    for (const campoErro of error.campos || []) {
      const alvo = $(`[data-erro="${CSS.escape(campoErro.campo)}"]`);
      if (alvo) { alvo.textContent = campoErro.mensagem; $(`[name="${CSS.escape(campoErro.campo)}"]`)?.setAttribute('aria-invalid','true'); }
    }
    $('#editor-erro').scrollIntoView({block:'nearest'});
  } finally { salvando = false; $('#salvar-editor').disabled = false; }
});

$('#confirmar-operacao').addEventListener('click', async () => {
  if (salvando || !acaoConfirmada) return;
  salvando = true;
  $('#confirmar-operacao').disabled = true;
  $('#confirmacao-erro').hidden = true;
  try {
    const mensagem = await acaoConfirmada();
    $('#confirmacao').close();
    await aposAlteracao(mensagem);
  } catch (error) {
    if (!$('#confirmacao').open) erroConexao(error);
    else { $('#confirmacao-erro').textContent = error.message; $('#confirmacao-erro').hidden = false; }
  } finally { salvando = false; $('#confirmar-operacao').disabled = false; }
});

document.addEventListener('click', async event => {
  const fechar = event.target.closest('[data-close]');
  if (fechar && !salvando) return $('#' + fechar.dataset.close).close();
  const alvo = event.target.closest('[data-action]');
  if (!alvo || alvo.disabled) return;
  const id = Number(alvo.dataset.id);
  try {
    switch (alvo.dataset.action) {
      case 'novo-material': return editarMaterial();
      case 'editar-material': return await editarMaterial(id);
      case 'novo-funcionario': return editarFuncionario();
      case 'editar-funcionario': return await editarFuncionario(id);
      case 'nova-movimentacao': return await novaMovimentacao();
      case 'repor-estoque': return await novaMovimentacao(id);
      case 'status-material': return await statusMaterial(id);
      case 'historico-material': location.hash = `movimentacoes?material=${id}`; return;
      case 'historico-funcionario': location.hash = `movimentacoes?funcionario=${id}`; return;
      case 'excluir-material':
      case 'excluir-funcionario': {
        const recurso = alvo.dataset.action === 'excluir-material' ? 'materiais' : 'funcionarios';
        return confirmar('Excluir cadastro?', 'Esta operação só é permitida quando não existe histórico de movimentações. A exclusão não pode ser desfeita.', async () => { await api(`${recurso}/${id}`,{metodo:'DELETE'}); return 'Cadastro excluído.'; }, 'Excluir cadastro');
      }
      case 'status-funcionario': {
        const item = (await api(`funcionarios/${id}`)).dados;
        return confirmar(`${item.ativo ? 'Inativar' : 'Ativar'} funcionário?`, `${item.nome}. Funcionários inativos não podem registrar novas movimentações.`, async () => { await api(`funcionarios/${id}/status`,{metodo:'PATCH',corpo:{ativo:!item.ativo}}); return 'Situação do funcionário atualizada.'; }, item.ativo ? 'Inativar' : 'Ativar');
      }
      case 'cancelar-movimentacao': return confirmar('Cancelar movimentação?', 'O saldo será estornado uma única vez. O registro permanece no histórico, com os valores originais. O cancelamento será bloqueado se deixar saldo negativo.', async () => { await api(`movimentacoes/${id}/cancelamento`,{metodo:'PATCH'}); return 'Movimentação cancelada e estoque atualizado.'; }, 'Cancelar movimentação');
      case 'pagina-anterior': estado.pagina = Math.max(0,estado.pagina - 1); return await carregarTela();
      case 'pagina-proxima': estado.pagina++; return await carregarTela();
      case 'notificacoes': return await ativarNotificacoes();
      case 'recarregar': return await atualizarTudo();
    }
  } catch (error) { toast(error.message,'error'); }
});

document.addEventListener('change', event => {
  if (event.target.id === 'filtro-material') location.hash = event.target.value ? `movimentacoes?material=${event.target.value}` : 'movimentacoes';
  if (event.target.id === 'filtro-funcionario') location.hash = event.target.value ? `movimentacoes?funcionario=${event.target.value}` : 'movimentacoes';
  if (['campo-materialId','campo-tipo'].includes(event.target.id)) atualizarPreview();
});
document.addEventListener('input', event => { if (event.target.id === 'campo-quantidade') atualizarPreview(); });
$$('dialog').forEach(dialog => dialog.addEventListener('cancel', event => { if (salvando) event.preventDefault(); }));
$('#abrir-menu').addEventListener('click', () => menu(!$('#sidebar').classList.contains('open')));
$('#nav-backdrop').addEventListener('click', () => menu(false));
document.addEventListener('keydown', event => { if (event.key === 'Escape') menu(false); });
document.addEventListener('keydown', event => {
  if (event.key !== 'Tab' || !$('#sidebar').classList.contains('open')) return;
  const links = $$('a', $('#sidebar'));
  if (event.shiftKey && document.activeElement === links[0]) { event.preventDefault(); links.at(-1).focus(); }
  else if (!event.shiftKey && document.activeElement === links.at(-1)) { event.preventDefault(); links[0].focus(); }
});
window.addEventListener('resize', () => menu(false));
$('#atualizar').addEventListener('click', () => atualizarTudo());
window.addEventListener('hashchange', navegacao);

async function atualizarTudo() {
  $('#atualizar').disabled = true;
  try { await catalogos(); await atualizarAlertas(); await carregarTela(); }
  catch (error) { erroConexao(error); }
  finally { $('#atualizar').disabled = false; }
}

async function inicializar() {
  cabecalho();
  try { await catalogos(); await atualizarAlertas(false); }
  catch (error) { erroConexao(error); }
  navegacao();
  setInterval(async () => {
    if (estado.carregando || salvando) return;
    try {
      await atualizarAlertas();
      if (!document.hidden && !$('#editor').open && !$('#confirmacao').open && (estado.rota === 'painel' || estado.rota === 'alertas')) await carregarTela({silencioso:true});
    } catch (error) { erroConexao(error); }
  },15000);
  document.addEventListener('visibilitychange', () => {
    if (!document.hidden && !salvando && !$('#editor').open && !$('#confirmacao').open) atualizarTudo();
  });
}

inicializar();
