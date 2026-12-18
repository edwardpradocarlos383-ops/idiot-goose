package com.ganso;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.Vec3;

/** Um minievento por vez. Toda vitória dá prêmio e paz; toda derrota tem troco. */
public class Minievento {
    public enum Tipo {
        PEGA_GANSO("pega", "catch", "PEGUE O GANSO", "Toque nele 3 vezes em 45s"),
        PATO_PATO_GANSO("patopato", "duckduckgoose", "PATO PATO GANSO", "Só toque quando eu disser GANSO!"),
        ESTATUA("estatua", "statue", "ESTÁTUA", "Parado quando aparecer PARE"),
        ESCONDE("esconde", "hide", "ESCONDE-ESCONDE", "Me ache em 60s. Siga o quente e frio"),
        OVO_QUENTE("ovo", "egg", "OVO QUENTE", "Selecione o ovo e toque em mim em 20s"),
        GANSO_MANDOU("mandou", "simon", "O GANSO MANDOU", "Só obedeça se o ganso mandar"),
        PEDAGIO("pedagio", "toll", "PEDÁGIO", "Me traga o que eu pedir"),
        PENAS("penas", "feathers", "CHUVA DE PENAS", "Junte 8 penas em 30s"),
        QUIZ("quiz", "quiz", "QUIZ DO GANSO", "Responda 1, 2 ou 3 no chat"),
        DIGITE("digite", "typing", "TRAVA-BICO", "Digite a frase igualzinha no chat"),
        CORRIDA("corrida", "race", "CORRIDA", "Passe pelos 3 círculos de brilho"),
        SIGA("siga", "follow", "SIGA O MESTRE", "Fique perto de mim por 30s");

        final String comando;
        final String cmdEn;
        final String titulo;
        final String regra;

        Tipo(String comando, String cmdEn, String titulo, String regra) {
            this.comando = comando;
            this.cmdEn = cmdEn;
            this.titulo = titulo;
            this.regra = regra;
        }
    }

    private static final String NOME_OVO = "Ovo Quente";
    private static final String[] ORDENS = {"AGACHE", "PULE", "OLHE PRO CÉU", "OLHE PRO CHÃO"};
    private static final Item[] PEDIDOS = {Items.BREAD, Items.DIRT, Items.COBBLESTONE, Items.STICK};

    private final Ganso g;
    private final ServerPlayer p;
    private final Tipo tipo;
    private final RandomSource r;

    private int t;
    private int pontos;
    private int rodada;
    private boolean terminou;
    private boolean sinal;     // GANSO dito / PARE ativo / ordem valendo
    private boolean obedeceu;
    private int ordem;
    private int fase;          // contagem dentro da rodada
    private Item pedido;
    private Vec3 parado;
    private float olhar;
    private final List<ItemEntity> penas = new ArrayList<>();
    private BlockPos ponto;
    private String certa;
    private String certa2;

    private static final String NOME_PENA = "Pena do Ganso";
    // pergunta, resposta certa
    private static final String[][] PERGUNTAS = {
            {"Mínimo de obsidianas pra um portal do Nether? 1) 10  2) 12  3) 14", "1"},
            {"O que domestica um lobo? 1) Carne  2) Osso  3) Trigo", "2"},
            {"De que bicho o creeper tem medo? 1) Cachorro  2) Galinha  3) Gato", "3"},
            {"Quantos olhos cabem no portal do End? 1) 9  2) 12  3) 16", "2"},
            {"Quem é o melhor animal? 1) Ganso  2) Qualquer outro  3) Você", "1"}
    };
    // frase em português, frase em inglês (aceita as duas, e o jogador vê a do idioma dele)
    private static final String[][] FRASES = {
            {"o ganso e meu mestre", "the goose is my master"},
            {"eu perdi para uma ave", "i lost to a bird"},
            {"quack quack sua majestade", "quack quack your majesty"},
            {"o rato roeu a roupa do ganso", "the rat gnawed the goose's coat"}
    };

    public Minievento(Ganso g, ServerPlayer p, Tipo tipo) {
        this.g = g;
        this.p = p;
        this.tipo = tipo;
        this.r = g.getRandom();
        Ganso.titulo(p, tipo.titulo, tipo.regra);
        g.falar("Hora de brincar: %s. %s", L.t(tipo.titulo), L.t(tipo.regra));
        switch (tipo) {
            case ESCONDE -> {
                BlockPos pos = g.acharEsconderijo(p.blockPosition());
                if (pos != null) {
                    g.teleportTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
                }
            }
            case OVO_QUENTE -> {
                ItemStack ovo = novoOvo();
                if (!p.getInventory().add(ovo)) {
                    p.drop(ovo, false);
                }
            }
            case PEDAGIO -> {
                pedido = PEDIDOS[r.nextInt(PEDIDOS.length)];
                g.falar("Quero 1x %s. Toque em mim segurando. 90s", new ItemStack(pedido).getHoverName());
            }
            case QUIZ -> {
                String[] q = PERGUNTAS[r.nextInt(PERGUNTAS.length)];
                certa = q[1];
                certa2 = q[1];
                g.falar("%s. 25s", L.t(q[0]));
            }
            case DIGITE -> {
                String[] f = FRASES[r.nextInt(FRASES.length)];
                certa = f[0];
                certa2 = f[1];
                g.falar("Digite: %s. 25s", L.t(f[0]));
            }
            default -> {
            }
        }
    }

    /** @return true quando o evento acabou. */
    public boolean tick() {
        if (terminou) {
            return true;
        }
        t++;
        if (t < 60) { // tempo para ler a regra
            return false;
        }
        switch (tipo) {
            case PEGA_GANSO -> pegaGanso();
            case PATO_PATO_GANSO -> patoPato();
            case ESTATUA -> estatua();
            case ESCONDE -> esconde();
            case OVO_QUENTE -> ovoQuente();
            case GANSO_MANDOU -> gansoMandou();
            case PEDAGIO -> pedagio();
            case PENAS -> chuvaDePenas();
            case QUIZ, DIGITE -> esperarResposta();
            case CORRIDA -> corrida();
            case SIGA -> siga();
        }
        return terminou;
    }

    private void ganhou(ItemStack premio) {
        limpar();
        terminou = true;
        g.premiar(p, premio);
    }

    private void perdeu() {
        limpar();
        terminou = true;
        g.punir(p);
    }

    public void cancelar() {
        limpar();
        terminou = true;
    }

    private void limpar() {
        if (tipo == Tipo.OVO_QUENTE) {
            for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
                if (ehOvo(p.getInventory().getItem(i))) {
                    p.getInventory().setItem(i, ItemStack.EMPTY);
                }
            }
        }
        if (tipo == Tipo.OVO_QUENTE) {
            apagarOvosDoChao();
        }
        if (tipo == Tipo.PENAS) {
            penas.forEach(pena -> {
                if (pena.isAlive()) {
                    pena.discard();
                }
            });
            for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
                if (ehPena(p.getInventory().getItem(i))) {
                    p.getInventory().setItem(i, ItemStack.EMPTY);
                }
            }
        }
    }

    private static boolean ehPena(ItemStack s) {
        return s.is(Items.FEATHER) && tem(s, "ganso_pena");
    }

    private void chuvaDePenas() {
        ServerLevel level = (ServerLevel) p.level();
        if (t % 20 == 0 && penas.size() < 14) {
            ItemStack pena = marcado(Items.FEATHER, "ganso_pena", NOME_PENA);
            ItemEntity item = new ItemEntity(level, p.getX() + r.nextInt(11) - 5, p.getY() + 3,
                    p.getZ() + r.nextInt(11) - 5, pena);
            level.addFreshEntity(item);
            penas.add(item);
        }
        correr(1.2);
        int juntou = 0;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            if (ehPena(p.getInventory().getItem(i))) {
                juntou += p.getInventory().getItem(i).getCount();
            }
        }
        barra("Penas: %s/8  |  %ss", juntou, (660 - t) / 20);
        if (juntou >= 8) {
            ganhou(new ItemStack(Items.ARROW, 16));
        } else if (t >= 660) {
            perdeu();
        }
    }

    private void esperarResposta() {
        g.getNavigation().stop();
        g.getLookControl().setLookAt(p, 30.0F, 30.0F);
        if (tipo == Tipo.DIGITE) {
            barra("Digite: %s  |  %ss", L.t(certa), (560 - t) / 20);
        } else {
            barra("Responda no chat  |  %ss", (560 - t) / 20);
        }
        if (t >= 560) {
            perdeu();
        }
    }

    /** @return true se a mensagem era a resposta de um evento. */
    public boolean ouvir(ServerPlayer quem, String texto) {
        if (terminou || !quem.getUUID().equals(p.getUUID()) || (tipo != Tipo.QUIZ && tipo != Tipo.DIGITE)) {
            return false;
        }
        if (texto.trim().equalsIgnoreCase(certa) || texto.trim().equalsIgnoreCase(certa2)) {
            ganhou(new ItemStack(tipo == Tipo.QUIZ ? Items.EMERALD : Items.GOLDEN_APPLE));
        } else {
            perdeu();
        }
        return true;
    }

    private void corrida() {
        g.getNavigation().stop();
        if (ponto == null) {
            ponto = g.acharEsconderijo(p.blockPosition());
            if (ponto == null) {
                g.falar("Não achei pista pra correr aqui. Fica pra próxima");
                cancelar();
                return;
            }
            g.teleportTo(ponto.getX() + 0.5, ponto.getY(), ponto.getZ() + 0.5);
            fase = 300;
        }
        fase--;
        if (t % 5 == 0) {
            for (int i = 0; i < 12; i++) {
                double a = i * Math.PI / 6;
                ((ServerLevel) p.level()).sendParticles(ParticleTypes.END_ROD, ponto.getX() + 0.5 + Math.cos(a) * 1.5,
                        ponto.getY() + 0.3, ponto.getZ() + 0.5 + Math.sin(a) * 1.5, 1, 0.0, 0.2, 0.0, 0.0);
            }
        }
        barra("Círculo %s/3  |  %ss", rodada + 1, fase / 20);
        if (p.position().distanceToSqr(ponto.getX() + 0.5, ponto.getY(), ponto.getZ() + 0.5) < 4.0) {
            rodada++;
            ponto = null;
            g.quack();
            if (rodada == 3) {
                ganhou(new ItemStack(Items.DIAMOND));
            }
        } else if (fase <= 0) {
            perdeu();
        }
    }

    private void siga() {
        correr(1.15);
        boolean perto = g.distanceToSqr(p) < 81;
        fase = perto ? 0 : fase + 1;
        if (perto) {
            pontos++;
        }
        barra("%s§f  |  %s/30s", L.t(perto ? "§aPerto" : "§cLONGE DEMAIS"), pontos / 20);
        if (pontos >= 600) {
            ganhou(new ItemStack(Items.COOKIE, 12));
        } else if (fase >= 100) {
            perdeu();
        }
    }

    private static ItemStack marcado(Item item, String marca, String nome) {
        ItemStack s = new ItemStack(item);
        CompoundTag tag = new CompoundTag();
        tag.putBoolean(marca, true);
        s.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        s.set(DataComponents.CUSTOM_NAME, L.t(nome));
        return s;
    }

    private static boolean tem(ItemStack s, String marca) {
        CustomData dados = s.get(DataComponents.CUSTOM_DATA);
        return dados != null && dados.copyTag().contains(marca);
    }

    static boolean ehOvo(ItemStack s) {
        return s.is(Items.EGG) && tem(s, "ganso_ovo");
    }

    private void barra(String chave, Object... args) {
        p.displayClientMessage(L.t(chave, args), true);
    }

    private void correr(double velocidade) {
        g.fugirDe(p, velocidade);
        if (g.distanceToSqr(p) > 20 * 20) {
            g.teleportSeguro(p.position(), 5);
        }
    }

    private void pegaGanso() {
        correr(2.3);
        int resta = (960 - t) / 20;
        barra("Toques: %s/3  |  %ss", pontos, resta);
        if (t >= 960) {
            perdeu();
        }
    }

    private void patoPato() {
        double angulo = t * 0.09;
        g.getNavigation().moveTo(p.getX() + Math.cos(angulo) * 2.5, p.getY(), p.getZ() + Math.sin(angulo) * 2.5, 1.3);
        fase++;
        if (sinal) {
            if (fase > 40) {
                perdeu(); // demorou
            }
        } else if (fase >= 25) {
            fase = 0;
            rodada++;
            if (rodada >= 4 && (r.nextInt(4) == 0 || rodada >= 12)) {
                sinal = true;
                Ganso.titulo(p, "GANSO!", "TOQUE NELE!");
            } else {
                // pegadinhas para quem se apressa
                Ganso.titulo(p, rodada > 2 && r.nextInt(4) == 0 ? "GANCHO..." : "pato...", "");
            }
            g.quack();
        }
    }

    private void estatua() {
        g.getNavigation().stop();
        g.getLookControl().setLookAt(p, 30.0F, 30.0F);
        fase--;
        if (fase <= 0) {
            sinal = !sinal;
            if (sinal) {
                rodada++;
                fase = 50;
                Ganso.titulo(p, "PARE!", "nem a cabeça");
            } else {
                if (rodada >= 4) {
                    ganhou(new ItemStack(Items.GOLDEN_APPLE));
                    return;
                }
                fase = 30 + r.nextInt(50);
                Ganso.titulo(p, "pode andar", "");
            }
            g.quack();
        } else if (sinal) {
            if (fase == 38) { // pouco mais de meio segundo para reagir
                parado = p.position();
                olhar = p.getYRot();
            } else if (fase < 38 && (p.position().distanceToSqr(parado) > 0.06 || Math.abs(p.getYRot() - olhar) > 8)) {
                perdeu();
            }
        }
    }

    private void esconde() {
        g.getNavigation().stop();
        double d = Math.sqrt(g.distanceToSqr(p));
        barra("%s§f  |  %ss", L.t(d < 5 ? "§cPELANDO" : d < 10 ? "§6Quente" : d < 18 ? "§eMorno" : "§bGelado"), (1260 - t) / 20);
        if (t % 100 == 0) {
            g.quack();
        }
        if (t % 200 == 0) {
            ((ServerLevel) g.level()).sendParticles(ParticleTypes.NOTE, g.getX(), g.getY() + 2, g.getZ(), 5, 0.2, 0.5, 0.2, 1.0);
        }
        if (t >= 1260) {
            perdeu();
        }
    }

    private ItemStack novoOvo() {
        return marcado(Items.EGG, "ganso_ovo", NOME_OVO);
    }

    private void apagarOvosDoChao() {
        for (ItemEntity solto : p.level().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(64),
                e -> ehOvo(e.getItem()))) {
            solto.discard();
        }
    }

    /** Se o ovo saiu do inventário (jogado fora com Q, por exemplo), ele volta para a mão do jogador. */
    private void garantirOvo() {
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            if (ehOvo(p.getInventory().getItem(i))) {
                return;
            }
        }
        if (p.getInventory().add(novoOvo())) {
            apagarOvosDoChao();
        }
    }

    private void ovoQuente() {
        garantirOvo();
        correr(1.25);
        int resta = (460 - t) / 20;
        barra("§cO ovo explode em %ss (de mentira. ou não)", resta);
        if (t % Math.max(4, resta) == 0) {
            g.quack();
        }
        if (t >= 460) {
            p.level().playSound(null, p.getX(), p.getY(), p.getZ(), GansoMod.CREEPER,
                    net.minecraft.sounds.SoundSource.NEUTRAL, 1.0F, 1.0F);
            ((ServerLevel) p.level()).sendParticles(ParticleTypes.EXPLOSION, p.getX(), p.getY() + 1, p.getZ(), 3, 0.5, 0.5, 0.5, 0.0);
            Ganso.empurrar(p, 1.5);
            perdeu();
        }
    }

    private void gansoMandou() {
        g.getNavigation().stop();
        g.getLookControl().setLookAt(p, 30.0F, 30.0F);
        if (fase == 0) {
            if (rodada == 5) {
                ganhou(new ItemStack(Items.EMERALD, 3));
                return;
            }
            rodada++;
            ordem = r.nextInt(ORDENS.length);
            sinal = r.nextInt(3) != 0; // o ganso mandou mesmo?
            obedeceu = false;
            fase = 60;
            parado = p.position();
            Ganso.titulo(p, ORDENS[ordem], sinal ? "o ganso mandou" : "alguém mandou");
            g.quack();
            return;
        }
        fase--;
        // meio segundo de tolerância para a ordem anterior
        if (fase < 50) {
            boolean fazendo = switch (ordem) {
                case 0 -> p.isShiftKeyDown();
                case 1 -> p.getY() > parado.y + 0.4;
                case 2 -> p.getXRot() < -60;
                default -> p.getXRot() > 60;
            };
            obedeceu |= fazendo;
        }
        if (fase == 0 && obedeceu != sinal) {
            perdeu();
        }
    }

    private void pedagio() {
        g.getLookControl().setLookAt(p, 30.0F, 30.0F);
        if (t % 10 == 0 && g.distanceToSqr(p) > 4) {
            g.getNavigation().moveTo(p, 1.4);
        }
        if (g.distanceToSqr(p) < 4 && t % 25 == 0) {
            Ganso.empurrar(p, 0.6);
            g.quack();
        }
        if (t >= 1800) {
            perdeu();
        }
    }

    /** Jogador bateu ou clicou no ganso durante o evento. */
    public void tocou(ServerPlayer quem) {
        if (terminou || quem != p || t < 60) {
            return;
        }
        switch (tipo) {
            case PEGA_GANSO -> {
                pontos++;
                if (pontos >= 3) {
                    ganhou(new ItemStack(Items.DIAMOND));
                } else {
                    g.teleportSeguro(p.position(), 7);
                    g.quack();
                }
            }
            case PATO_PATO_GANSO -> {
                if (sinal) {
                    ganhou(new ItemStack(Items.COOKIE, 8));
                } else {
                    perdeu();
                }
            }
            case ESCONDE -> ganhou(new ItemStack(Items.GOLDEN_CARROT, 5));
            case OVO_QUENTE -> {
                if (ehOvo(p.getMainHandItem())) {
                    ganhou(new ItemStack(Items.CAKE));
                }
            }
            case PEDAGIO -> {
                if (p.getMainHandItem().is(pedido)) {
                    p.getMainHandItem().shrink(1);
                    ganhou(new ItemStack(Items.EMERALD));
                }
            }
            default -> {
            }
        }
    }
}
