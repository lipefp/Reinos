package br.reinos.colonia;

import br.reinos.ReinosPlugin;
import br.reinos.modelo.Dados;
import br.reinos.dados.PagamentoHut;
import java.nio.file.Files;
import java.nio.file.Path;
import org.bukkit.Bukkit;
import java.io.IOException;
import java.util.*;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.type.Lectern;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BookMeta;

/** Regras únicas para o menu do atril e os comandos legados. */
public final class HutsJogo {
    private final ReinosPlugin plugin;
    private final RegistroHuts registro;
    private final Path arquivoHuts;
    private final MelhoriasHut melhorias;
    private final Map<UUID, Location> primeira = new HashMap<>();

    public HutsJogo(ReinosPlugin plugin) {
        this.plugin = plugin;
        Path pasta = plugin.getDataFolder().toPath();
        arquivoHuts = pasta.resolve("huts.yml");
        registro = ArquivoHuts.carregar(arquivoHuts);
        melhorias = new MelhoriasHut(pasta.resolve("melhoria-hut.yml"));
        Bukkit.getScheduler().runTaskTimer(plugin, this::retomarMelhoriaPendente, 1L, 200L);
    }

 public Hut posto(Dados.Reino r, org.bukkit.entity.Mob m, Hut.Tipo tipo){
  int indice=m.getPersistentDataContainer().getOrDefault(plugin.vida.kIndice,org.bukkit.persistence.PersistentDataType.INTEGER,-1);
  return registro.doReino(r.id).stream().filter(h->h.tipo()==tipo&&h.mundo().equals(m.getWorld().getName())&&h.trabalhadores().contains(indice)).findFirst().orElse(null);
 }
 public boolean areaDeOutraHut(Dados.Reino r,Block b){
  return registro.doReino(r.id).stream().anyMatch(h->h.tipo()!=Hut.Tipo.LENHADOR&&h.mundo().equals(b.getWorld().getName())&&h.area().contem(b.getX(),b.getY(),b.getZ()));
 }
 public boolean emAreaDePosto(Dados.Reino reino, Block bloco) {
  return registro.doReino(reino.id).stream().anyMatch(posto ->
   posto.mundo().equals(bloco.getWorld().getName()) && posto.area().contem(bloco.getX(), bloco.getY(), bloco.getZ()));
 }
 public Area areaLenhador(Dados.Reino r, org.bukkit.entity.Mob m){Hut h=posto(r,m,Hut.Tipo.LENHADOR);return h==null?null:h.area();}
 public boolean permiteTrabalho(Dados.Reino r, org.bukkit.entity.Mob m, Block alvo){
  Hut h=posto(r,m,Hut.Tipo.LENHADOR);
  if(h==null)return registro.doReino(r.id).stream().noneMatch(x->x.tipo()==Hut.Tipo.LENHADOR);
  return h.area().contem(alvo.getX(),alvo.getY(),alvo.getZ());
 }
 public List<Hut> armazens(Dados.Reino reino) {
  return registro.doReino(reino.id).stream().filter(hut -> hut.tipo() == Hut.Tipo.ARMAZEM).toList();
 }

    Dados.Reino reino(Player p) {
        return plugin.armazem.reinoDe(p.getUniqueId());
    }

    Hut achar(Block b) {
        return registro.todas().stream().filter(h -> h.mundo().equals(b.getWorld().getName())
            && h.x() == b.getX() && h.y() == b.getY() && h.z() == b.getZ()).findFirst().orElse(null);
    }

    List<Hut> listar(Dados.Reino r) {
        return registro.doReino(r.id);
    }

    void sair(Player p) {
        primeira.remove(p.getUniqueId());
    }

    void exigirDono(Player p, Dados.Reino r) {
        if (r == null || reino(p) != r || !p.getUniqueId().equals(r.dono))
            throw new IllegalArgumentException("Apenas o soberano administra as construções.");
    }

    private Hut salvar(Player p, Dados.Reino r, Hut anterior, Hut novo) {
        exigirDono(p, r);
        if (!r.id.equals(novo.reinoId()) || !Objects.equals(registro.obter(novo.id()).orElse(null), anterior))
            throw new IllegalStateException("A construção mudou. Abra o atril novamente.");
        RegistroHuts copia = registro.copia();
        copia.registrar(novo);
        gravar(copia);
        registro.registrar(novo);
        return novo;
    }

    private void gravar(RegistroHuts copia) {
        try {
            ArquivoHuts.salvar(arquivoHuts, copia);
        } catch (IOException erro) {
            plugin.getLogger().severe("Falha ao salvar huts.yml: " + erro.getMessage());
            throw new IllegalStateException("Não foi possível salvar a construção.", erro);
        }
    }

    /** Desfaz só o registro. Blocos, itens e moradores ficam, e a área pode ser registrada de novo. */
    void apagar(Player p, Dados.Reino r, Hut h) {
        exigirDono(p, r);
        Hut atual = registro.obter(h.id()).filter(hut -> hut.reinoId().equals(r.id))
            .orElseThrow(() -> new IllegalStateException("Essa construção não existe mais."));
        PagamentoHut ordem = melhorias.pendente();
        if (ordem != null && ordem.reino().equals(r.id) && (ordem.hut().equals(atual.id())
            || ordem.baixas().stream().anyMatch(baixa -> atual.inventarios().contains(baixa.posicao())))) {
            throw new IllegalStateException("A construção participa de uma melhoria aguardando confirmação.");
        }
        RegistroHuts copia = registro.copia();
        copia.apagar(h.id());
        gravar(copia);
        registro.apagar(h.id());
        plugin.estoqueBau.liberarVinculos(r, atual);
    }

    Hut registrar(Player p, Dados.Reino r, Block b, Hut.Tipo tipo, Area area) {
        exigirDono(p, r);
        if (b == null || !b.getWorld().equals(p.getWorld()) || !(b.getBlockData() instanceof Lectern atril)
            || atril.hasBook() || achar(b) != null)
            throw new IllegalArgumentException("Escolha um atril vazio e livre.");
        Hut.Tipo marcador = MarcadoresHuts.tipo(b);
        if (marcador != null && marcador != tipo)
            throw new IllegalArgumentException("Este marcador identifica apenas " + MarcadoresHuts.id(marcador) + ".");
        if (!area.tamanhoValido(64, 32) || !area.contem(b.getX(), b.getY(), b.getZ()))
            throw new IllegalArgumentException("Inclua o atril na área de até 64 × 32 × 64.");
        String mundo = b.getWorld().getName();
        for (int x : new int[]{area.minX(), area.maxX()})
            for (int z : new int[]{area.minZ(), area.maxZ()})
                if (plugin.reinos.reinoEm(mundo, x, z) != r)
                    throw new IllegalArgumentException("Marque os quatro cantos dentro do reino.");
        if (plugin.reinos.reinoEm(mundo, b.getX(), b.getZ()) != r || plugin.noSpawnProtegido(b.getLocation()))
            throw new IllegalArgumentException("Atril fora do reino ou em área protegida.");
        String id = "hut-" + UUID.randomUUID().toString().substring(0, 8);
        return salvar(p, r, null, new Hut(id, r.id, mundo, tipo, b.getX(), b.getY(), b.getZ(),
            1, area, List.of(), List.of()));
    }

    Hut trabalhador(Player p, Dados.Reino r, Hut h, int indice, boolean atribuir) {
        List<Integer> equipe = new ArrayList<>(h.trabalhadores());
        if (atribuir) {
            if (indice < 0 || indice >= r.cidadaos()) throw new IllegalArgumentException("Cidadão indisponível.");
            if (!equipe.contains(indice)) equipe.add(indice);
        } else equipe.remove(Integer.valueOf(indice));
        return salvar(p, r, h, new Hut(h.id(), h.reinoId(), h.mundo(), h.tipo(), h.x(), h.y(), h.z(),
            h.nivel(), h.area(), equipe, h.inventarios(), h.anexos()));
    }

    Hut vincular(Player p, Dados.Reino r, Hut h, Block b, String categoria) {
        exigirDono(p, r);
        var partes = plugin.estoqueBau.validarVinculo(r, h, b, categoria);
        List<String> vinculo = partes.stream().map(plugin.estoqueBau::coordenadasHut).toList();
        boolean externo = partes.stream().anyMatch(parte -> !h.area().contem(parte.getX(), parte.getY(), parte.getZ()));
        List<List<String>> anexos = new ArrayList<>(h.anexos());
        if (externo && !anexos.contains(vinculo)) {
            if (anexos.size() >= ProgressoHut.Beneficios.de(h.tipo(), h.nivel()).limiteAnexos()) {
                throw new IllegalArgumentException("O nível do armazém não libera outra vaga de anexo.");
            }
            anexos.add(vinculo);
        }
        Set<String> chaves = new LinkedHashSet<>(h.inventarios());
        chaves.addAll(vinculo);
        Hut nova = salvar(p, r, h, new Hut(h.id(), h.reinoId(), h.mundo(), h.tipo(), h.x(), h.y(), h.z(),
            h.nivel(), h.area(), h.trabalhadores(), List.copyOf(chaves), anexos));
        plugin.estoqueBau.marcarVinculo(nova, partes, categoria);
        return nova;
    }

    /** A quebra de uma metade libera a vaga do recipiente inteiro, sem mover seus itens. */
    public void removerAnexoQuebrado(Dados.Reino reino, Block bloco) {
        String chave = plugin.estoqueBau.coordenadasHut(bloco);
        for (Hut h : armazens(reino)) {
            var anexo = h.anexos().stream().filter(partes -> partes.contains(chave)).findFirst();
            if (anexo.isEmpty()) continue;
            var partes = anexo.orElseThrow();
            var inventarios = h.inventarios().stream().filter(item -> !partes.contains(item)).toList();
            var anexos = h.anexos().stream().filter(item -> !item.equals(partes)).toList();
            var novo = new Hut(h.id(), h.reinoId(), h.mundo(), h.tipo(), h.x(), h.y(), h.z(),
                h.nivel(), h.area(), h.trabalhadores(), inventarios, anexos);
            RegistroHuts copia = registro.copia();
            copia.registrar(novo);
            try {
                gravar(copia);
                registro.registrar(novo);
                plugin.estoqueBau.liberarAnexo(reino, h, partes);
            } catch (IllegalStateException erro) {
                plugin.getLogger().warning("A vaga do anexo de " + h.id() + " aguarda nova vinculação.");
            }
            return;
        }
    }

    public ProgressoHut progresso(Dados.Reino reino, Hut hut) {
        Hut atual = registro.obter(hut.id()).filter(h -> h.reinoId().equals(reino.id))
            .orElseThrow(() -> new IllegalArgumentException("Hut não encontrada."));
        var beneficios = ProgressoHut.Beneficios.de(atual.tipo(), atual.nivel());
        var proxima = Optional.<ProgressoHut.Melhoria>empty();
        if (atual.nivel() < 5) {
            int nivel = atual.nivel() + 1;
            proxima = Optional.of(new ProgressoHut.Melhoria(ProgressoHut.Beneficios.de(atual.tipo(), nivel),
                "madeira", 16 * atual.nivel(), plugin.estoqueBau.totalDisponivel(reino, "madeira"), nivel,
                reino.nivel, melhorias.temPendente()));
        }
        var estoque = atual.tipo() == Hut.Tipo.ARMAZEM ? plugin.estoqueBau.resumo(reino, atual)
            : new br.reinos.servico.EstoqueBau.ResumoArmazem(0, 0, 0);
        return new ProgressoHut(atual.id(), atual.tipo(), beneficios, proxima,
            atual.anexos().size(), estoque.depositos(), estoque.slots(), estoque.livres());
    }

    Hut melhorar(Player p, Dados.Reino r, Hut h) {
        exigirDono(p, r);
        if (registro.obter(h.id()).filter(h::equals).isEmpty()) {
            throw new IllegalStateException("A construção mudou. Abra o atril novamente.");
        }
        ProgressoHut.Melhoria proxima = progresso(r, h).proxima()
            .orElseThrow(() -> new IllegalArgumentException("Nível máximo."));
        if (proxima.pagamentoPendente()) throw new IllegalStateException("Há uma melhoria aguardando confirmação.");
        if (r.nivel < proxima.nivelReinoMinimo()) throw new IllegalArgumentException("Nível do reino insuficiente.");
        if (proxima.madeiraDisponivel() < proxima.custo()) {
            throw new IllegalArgumentException("A melhoria exige " + proxima.custo() + " madeiras no estoque.");
        }
        if (Files.isDirectory(arquivoHuts)) throw new IllegalStateException("Não foi possível salvar a construção.");
        try {
            PagamentoHut ordem = plugin.estoqueBau.planejarMelhoria(r, h, proxima.custo());
            melhorias.gravar(ordem);
            return concluirMelhoria(ordem);
        } catch (IOException erro) {
            throw new IllegalStateException(melhorias.temPendente()
                ? "A melhoria aguarda a confirmação do pagamento." : "Não foi possível preparar a melhoria.", erro);
        }
    }

    public boolean reinoEmPagamento(Dados.Reino reino) {
        PagamentoHut ordem = melhorias.pendente();
        return ordem != null && ordem.reino().equals(reino.id) && ordem.fundadoEm() == reino.fundadoEm;
    }

    public boolean depositoEmPagamento(Block bloco) {
        PagamentoHut ordem = melhorias.pendente();
        return ordem != null && ordem.mundo().equals(bloco.getWorld().getUID()) && ordem.baixas().stream()
            .anyMatch(baixa -> baixa.posicao().equals(plugin.estoqueBau.coordenadasHut(bloco)));
    }

    private Hut concluirMelhoria(PagamentoHut ordem) throws IOException {
        Hut atual = registro.obter(ordem.hut()).filter(h -> h.reinoId().equals(ordem.reino()))
            .orElseThrow(() -> new IOException("Construção da ordem indisponível"));
        if (atual.nivel() == ordem.nivelAnterior()) {
            Dados.Reino reino = plugin.armazem.reinos.get(ordem.reino());
            if (reino == null || reino.fundadoEm != ordem.fundadoEm()) {
                throw new IOException("Reino da ordem indisponível");
            }
            melhorias.gravar(ordem);
            plugin.estoqueBau.confirmarMelhoria(ordem, reino);
            Hut melhorada = atual.evoluir();
            RegistroHuts copia = registro.copia();
            copia.registrar(melhorada);
            ArquivoHuts.salvar(arquivoHuts, copia);
            registro.registrar(melhorada);
            atual = melhorada;
        } else if (atual.nivel() != ordem.nivelAnterior() + 1) {
            throw new IOException("Nível incompatível com a ordem de melhoria");
        }
        melhorias.gravar(null);
        return atual;
    }

    private void retomarMelhoriaPendente() {
        PagamentoHut ordem = melhorias.pendente();
        if (ordem == null) return;
        try {
            concluirMelhoria(ordem);
        } catch (IOException | IllegalStateException erro) {
            plugin.getLogger().warning("Melhoria " + ordem.id() + " pendente: " + erro.getMessage());
        }
    }

    public void comando(Player p, String[] a) {
        Dados.Reino r = reino(p);
        if (r == null) { p.sendMessage("Entre em um reino primeiro."); return; }
        if (a.length < 2) {
            p.sendMessage("Clique com a mão vazia em um atril sem livro para criar uma construção.");
            p.sendMessage("/reino hut marcar | registrar <tipo> | listar | atribuir/remover <id> <índice> | bau <id> [categoria] | melhorar <id> | apagar <id> | cronicas");
            return;
        }
        String op = a[1].toLowerCase(Locale.ROOT);
        if (op.equals("cronicas")) { cronicas(p); return; }
        if (op.equals("painel")) { plugin.painelHuts.abrir(p); return; }
        if (op.equals("listar")) {
            for (Hut h : listar(r)) p.sendMessage(h.id() + " " + h.tipo() + " nível " + h.nivel() + " trabalhadores " + h.trabalhadores());
            return;
        }
        try {
            exigirDono(p, r);
            if (op.equals("marcar")) {
                primeira.put(p.getUniqueId(), p.getLocation().toBlockLocation());
                p.sendMessage("Vá ao canto oposto e use /reino hut registrar <tipo> olhando para o atril.");
                return;
            }
            if (a.length < 3) throw new IllegalArgumentException("Informe o tipo ou ID da construção.");
            if (op.equals("registrar")) {
                Location inicio = primeira.get(p.getUniqueId()), fim = p.getLocation();
                if (inicio == null || !fim.getWorld().equals(inicio.getWorld()))
                    throw new IllegalArgumentException("Marque um canto neste mundo.");
                Area area = Area.entre(inicio.getBlockX(), inicio.getBlockY(), inicio.getBlockZ(),
                    fim.getBlockX(), fim.getBlockY(), fim.getBlockZ());
                Hut h = registrar(p, r, p.getTargetBlockExact(6), Hut.Tipo.valueOf(a[2].toUpperCase(Locale.ROOT)), area);
                sair(p);
                p.sendMessage("Hut " + h.id() + " registrada. Clique no atril.");
                return;
            }
            Hut h = registro.obter(a[2]).filter(x -> x.reinoId().equals(r.id))
                .orElseThrow(() -> new IllegalArgumentException("Hut não encontrada."));
            switch (op) {
                case "atribuir", "remover" -> {
                    if (a.length < 4) throw new IllegalArgumentException("Informe o índice do cidadão.");
                    trabalhador(p, r, h, Integer.parseInt(a[3]), op.equals("atribuir"));
                }
                case "bau" -> vincular(p, r, h, p.getTargetBlockExact(6), a.length >= 4 ? a[3].toLowerCase(Locale.ROOT) : "");
                case "melhorar" -> melhorar(p, r, h);
                case "apagar" -> {
                    apagar(p, r, h);
                    p.sendMessage("Construção apagada. Os blocos e itens continuam no lugar.");
                    return;
                }
                default -> throw new IllegalArgumentException("Operação desconhecida.");
            }
            p.sendMessage("Hut atualizada.");
        } catch (IllegalArgumentException | IllegalStateException erro) {
            p.sendMessage("Operação recusada. " + erro.getMessage());
        }
    }

    void cronicas(Player p) {
        ItemStack livro = new ItemStack(Material.WRITTEN_BOOK);
        livro.editMeta(BookMeta.class, meta -> {
            meta.title(Component.text("Crônicas do Reino"));
            meta.author(Component.text("REINOS"));
            meta.addPages(Component.text("Renaissance R0.3\n\nClique com a mão vazia em um atril sem livro. Escolha a construção, confira o terreno e confirme.\n\nO atril passa a ser seu painel."),
                Component.text("Lenhador\n\nInclua árvores naturais na área. Abra a equipe no atril e escolha um cidadão.\n\nArmazém\n\nEscolha a categoria e clique no baú. Inclua as duas metades na área."));
        });
        p.openBook(livro);
    }
}
