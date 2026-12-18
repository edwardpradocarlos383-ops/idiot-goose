package com.ganso;

import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

public class Ganso extends PathfinderMob {
    private UUID dono;     // quem o ganso azucrina
    private UUID criador;  // quem invocou (pode ser outro jogador)
    private Minievento evento;

    private int proximaFala = 120;
    private int proximaTravessura = 100;
    private int proximoEvento = 3600 + (int) (Math.random() * 3600);
    private int paz;
    private int pazRecarga;
    private int fugindo;
    private int comendo;
    private int naCara;
    private int golpes;
    private int jockey;
    private int recargaLuta;
    private int atraso;
    private int serenata;
    private int esquiva;
    private Component resposta;
    private int respostaEm;
    private int contagemTroca = 1800;

    // barco: 0 = montado, 1 = nadando ao lado, 2 = voando ao lado
    private int modoBarco = -1;
    private int ultimoModoBarco = -1;

    // sequestro pela cabeça
    private int voo;
    private int vooTick;
    private int vooMin;
    private int vooExtra;
    private Vec3 vooDir = Vec3.ZERO;
    private double vooY0;

    public Ganso(EntityType<? extends Ganso> tipo, Level level) {
        super(tipo, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder atributos() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 0.34)
                .add(Attributes.FOLLOW_RANGE, 48.0)
                .add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
    }

    private int tempo(int base) {
        return Math.max(10, (int) (base / Config.get().intensity));
    }

    // ---------- identidade ----------

    public void setDono(ServerPlayer player) {
        dono = player.getUUID();
    }

    public void setCriador(ServerPlayer player) {
        criador = player.getUUID();
    }

    /** O ganso está azucrinando este jogador. */
    public boolean ehDono(ServerPlayer player) {
        return player.getUUID().equals(dono);
    }

    /** Este jogador invocou o ganso. */
    public boolean ehMeu(ServerPlayer player) {
        UUID id = player.getUUID();
        return id.equals(criador) || (criador == null && id.equals(dono));
    }

    public void setNome(String nome) {
        String limpo = nome.length() > 24 ? nome.substring(0, 24) : nome;
        // Branco com sombra laranja, pra destacar como nick de player.
        setCustomName(Component.literal(limpo)
                .withStyle(s -> s.withColor(0xFFFFFF).withBold(true).withShadowColor(0xFFC85A00)));
        setCustomNameVisible(true);
    }

    private String nome() {
        return getCustomName() == null ? "Ganso" : getCustomName().getString();
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        if (dono != null) {
            output.store("Dono", UUIDUtil.CODEC, dono);
        }
        if (criador != null) {
            output.store("Criador", UUIDUtil.CODEC, criador);
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        dono = input.read("Dono", UUIDUtil.CODEC).orElse(null);
        criador = input.read("Criador", UUIDUtil.CODEC).orElse(null);
        setNoGravity(false); // caso o mundo tenha sido salvo no meio de um pulo
    }

    // ---------- imortalidade ----------

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.getEntity() instanceof ServerPlayer player) {
            level.sendParticles(ParticleTypes.ANGRY_VILLAGER, getX(), getY() + 1.2, getZ(), 3, 0.3, 0.2, 0.3, 0.0);
            quack();
            if (naCara > 0 && ehDono(player)) {
                // Precisa de 3 golpes para arrancar o ganso da cara.
                if (++golpes >= 3) {
                    desagarrar(player);
                }
            } else if (evento != null) {
                evento.tocou(player);
            } else if (voo == 0 && random.nextInt(3) == 0) {
                falar(Falas.sortear(random, "Bater em ganso? Que feio", "Nem fez cócegas", "Isso vai pro meu caderninho"));
                empurrar(player, 0.9);
            }
        }
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distancia) {
        return false;
    }

    /** Mobs montados não podem dirigir o ganso: quem manda é ele. */
    @Override
    public LivingEntity getControllingPassenger() {
        return null;
    }

    /** Jogador agarrado fica pendurado debaixo do ganso, pela cabeça. */
    public Vec3 getPassengerAttachmentPoint(Entity passageiro, EntityDimensions dims, float escala) {
        if (passageiro instanceof Player) {
            return new Vec3(0.0, -1.2, 0.0);
        }
        return new Vec3(0.0, 0.7, 0.0);
    }

    /** Nenhum item roubado se perde, mesmo se o ganso for apagado. */
    @Override
    public void remove(RemovalReason motivo) {
        if (motivo.shouldDestroy() && level() instanceof ServerLevel) {
            soltarItem();
        }
        super.remove(motivo);
    }

    public void irEmbora() {
        cancelarEvento();
        soltarItem();
        ejectPassengers();
        discard();
    }

    @Override
    public void aiStep() {
        super.aiStep();
        Vec3 v = getDeltaMovement();
        if (!onGround() && !isNoGravity() && v.y < 0) {
            setDeltaMovement(v.multiply(1.0, 0.6, 1.0));
        }
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand == InteractionHand.MAIN_HAND && player instanceof ServerPlayer sp && naCara == 0 && voo == 0) {
            if (evento != null) {
                evento.tocou(sp);
            } else {
                quack();
                falar(Falas.sortear(random, "Tira a mão de mim", "Carinho custa um item", "Não sou galinha, respeita"));
                empurrar(sp, 0.7);
            }
        }
        return InteractionResult.SUCCESS;
    }

    // ---------- cérebro ----------

    private ServerPlayer alvo(ServerLevel level) {
        if (dono != null) {
            var lista = level.getServer().getPlayerList();
            ServerPlayer vitima = lista.getPlayer(dono);
            if (vitima != null) {
                return vitima;
            }
            // Vítima saiu do servidor: procura outra, mas só se quem invocou o ganso continua online.
            // Senão ele dorme, para não azucrinar quem nunca pediu.
            if (Config.get().switchVictim && criador != null && lista.getPlayer(criador) != null && trocarAlvo()) {
                return lista.getPlayer(dono);
            }
            return null;
        }
        return level.getNearestPlayer(this, 64.0) instanceof ServerPlayer sp ? sp : null;
    }

    private void cancelarEvento() {
        if (evento != null) {
            evento.cancelar();
            evento = null;
        }
    }

    public void seguirAte(ServerPlayer p) {
        cancelarEvento();
        abortarVoo();
        stopRiding();
        ejectPassengers();
        teleportTo((ServerLevel) p.level(), p.getX(), p.getY(), p.getZ(), Set.of(), getYRot(), getXRot(), false);
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (pazRecarga > 0) {
            pazRecarga--;
        }
        ServerPlayer p = alvo(level);
        // Mantém o próprio chunk carregado: assim o ganso continua "vivo" para ir atrás do dono.
        if (p != null && ehDono(p) && tickCount % 20 == 1) {
            level.getChunkSource().addTicketWithRadius(TicketType.PORTAL, chunkPosition(), 2);
        }
        if (p == null || !p.isAlive() || p.isSpectator()) {
            getNavigation().stop();
            cancelarEvento();
            abortarVoo();
            return;
        }

        // Dono em outra dimensão (portal, /tp, End): vai atrás depois de 2 segundos.
        if (p.level() != level) {
            if (++atraso >= 5) {
                atraso = 0;
                seguirAte(p);
            }
            return;
        }
        atraso = 0;

        if (voo > 0) {
            voar(level, p);
            return;
        }

        // Preso dentro de uma parede? Sai dali.
        if (naCara == 0 && !isPassenger() && !level.noCollision(this)) {
            teleportSeguro(p.position(), 3);
            return;
        }

        // Ficou para trás (corrida, elytra, teleporte)? Aparece do lado.
        double limite = evento != null ? 48.0 : 20.0;
        if (distanceToSqr(p) > limite * limite || getY() < level.getMinY()) {
            cancelarEvento();
            soltarItem();
            stopRiding();
            setNoGravity(false);
            modoBarco = -1;
            teleportSeguro(p.position(), 3);
            getNavigation().stop();
            return;
        }

        if (resposta != null && --respostaEm <= 0) {
            falar(resposta);
            resposta = null;
        }
        if (serenata > 0 && --serenata % 7 == 0) {
            quack();
        }

        if (evento != null) {
            if (evento.tick()) {
                evento = null;
                proximoEvento = tempo(4800 + random.nextInt(4800));
                contagemTroca = Math.min(contagemTroca, 300); // acabou a brincadeira: próxima vítima
            }
            return;
        }

        if (--contagemTroca <= 0) {
            contagemTroca = intervaloTroca();
            if (Config.get().switchVictim && voo == 0 && naCara == 0 && trocarAlvo()) {
                return;
            }
        }

        if (pegarCarona(p)) {
            return;
        }

        // Item no bico depois de recarregar o mundo ou trocar de dimensão: foge e solta.
        if (!bicoLivre() && fugindo == 0 && comendo == 0) {
            fugindo = 100;
        }

        getLookControl().setLookAt(p, 30.0F, 30.0F);

        if (jockey > 0 && --jockey == 0) {
            ejectPassengers();
        }

        if (naCara > 0) {
            ficarNaCara(p);
            return;
        }

        if (--proximaFala <= 0) {
            falar(Falas.paraSituacao(p, random));
            proximaFala = tempo(300 + random.nextInt(500));
        }

        if (comendo > 0) {
            mastigar(level);
            return;
        }

        if (fugindo > 0) {
            fugir(p);
            return;
        }

        if (paz > 0) {
            paz--;
        } else {
            if (recargaLuta > 0) {
                recargaLuta--;
            } else if (lutando(p) && distanceToSqr(p) < 36 && random.nextInt(12) == 0) {
                if (roubar(p, p.getInventory().getSelectedSlot())) {
                    falar("Vai lutar com o quê agora?");
                    recargaLuta = tempo(500);
                    return;
                }
            }
            if (--proximoEvento <= 0) {
                if (Config.get().miniEvents) {
                    iniciarEvento(null);
                } else {
                    proximoEvento = 6000;
                }
                return;
            }
            if (jockey == 0 && --proximaTravessura <= 0) {
                if (distanceToSqr(p) < 9) {
                    Travessuras.aprontar(this, level, p);
                    proximaTravessura = tempo(80 + random.nextInt(160));
                } else {
                    getNavigation().moveTo(p, 1.8);
                    proximaTravessura = 1;
                }
                return;
            }
        }

        if (tickCount % 10 == 0) {
            if (distanceToSqr(p) > 9) {
                getNavigation().moveTo(p, lutando(p) ? 1.8 : 1.3);
            } else {
                getNavigation().stop();
                // Bicada: empurrãozinho sem dano.
                if (paz == 0 && distanceToSqr(p) < 6.25 && random.nextInt(Math.max(2, tempo(8))) == 0) {
                    empurrar(p, 0.45);
                    quack();
                }
            }
        }
    }

    private static boolean lutando(ServerPlayer p) {
        return (p.getLastHurtMob() != null && p.tickCount - p.getLastHurtMobTimestamp() < 60)
                || (p.getLastHurtByMob() != null && p.tickCount - p.getLastHurtByMobTimestamp() < 60);
    }

    // ---------- troca de vítima ----------

    private int intervaloTroca() {
        return (int) (Config.get().switchVictimMinutes * 1200 * (0.6 + random.nextDouble() * 0.8));
    }

    /** Passa a azucrinar outro jogador (se houver) e vai até ele. */
    public boolean trocarAlvo() {
        if (!(level() instanceof ServerLevel level)) {
            return false;
        }
        var lista = level.getServer().getPlayerList();
        ServerPlayer atual = dono == null ? null : lista.getPlayer(dono);
        java.util.List<ServerPlayer> candidatos = new java.util.ArrayList<>();
        for (ServerPlayer sp : lista.getPlayers()) {
            if (sp.isAlive() && !sp.isSpectator() && !sp.getTags().contains("ganso_recusa") && sp != atual) {
                candidatos.add(sp);
            }
        }
        if (candidatos.isEmpty()) {
            return false;
        }
        ServerPlayer novo = candidatos.get(random.nextInt(candidatos.size()));
        if (atual != null) {
            falar("Cansei de %s. Próxima vítima: %s", atual.getName(), novo.getName());
        }
        definirAlvo(novo);
        falar("Cheguei, %s. Soube que você é o mais divertido", novo.getName());
        return true;
    }

    /** Muda a vítima, solta o que estiver no bico e vai até ela. */
    public void definirAlvo(ServerPlayer novo) {
        soltarItem();
        dono = novo.getUUID();
        contagemTroca = intervaloTroca();
        modoBarco = -1;
        naCara = 0;
        setNoGravity(false);
        seguirAte(novo);
    }

    // ---------- barco ----------

    private static boolean ehBarco(Entity e) {
        String tipo = BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath();
        return tipo.endsWith("boat") || tipo.endsWith("raft");
    }

    /** Quando o dono entra num barco, o ganso sorteia um jeito novo de acompanhar. Nunca repete o último. */
    private boolean pegarCarona(ServerPlayer p) {
        Entity barco = p.getVehicle();
        if (barco == null || !ehBarco(barco)) {
            if (modoBarco != -1) {
                modoBarco = -1;
                setNoGravity(false);
                if (isPassenger()) {
                    stopRiding();
                }
            }
            return false;
        }
        if (modoBarco == -1) {
            int novo;
            do {
                novo = random.nextInt(3);
            } while (novo == ultimoModoBarco);
            if (novo == 0 && barco.getPassengers().size() >= 2) {
                novo = 1 + random.nextInt(2);
                if (novo == ultimoModoBarco) {
                    novo = 3 - novo;
                }
            }
            modoBarco = novo;
            ultimoModoBarco = novo;
            ejectPassengers();
            getNavigation().stop();
            falar(switch (novo) {
                case 0 -> "Pra onde vamos, motorista?";
                case 1 -> "Vou nadando do lado. Vê se não me atropela";
                default -> "Vou voando do lado. Esse barco é lento demais";
            });
        }
        if (modoBarco == 0) {
            setNoGravity(false);
            if (getVehicle() != barco && !startRiding(barco, true, true)) {
                modoBarco = -1; // sem lugar: sorteia de novo
                return true;
            }
            if (random.nextInt(240) == 0) {
                falar(Falas.sortear(random, "Já chegou? Já chegou? Já chegou?", "Você rema como quem pede desculpa",
                        "Vira ali. Não, ali. Errou", "Enjoei. A culpa é sua"));
            } else if (random.nextInt(100) == 0) {
                quack();
            }
        } else {
            acompanhar(barco, modoBarco == 2);
        }
        return true;
    }

    private void acompanhar(Entity barco, boolean voar) {
        if (isPassenger()) {
            stopRiding();
        }
        setNoGravity(voar);
        double yaw = Math.toRadians(barco.getYRot());
        // Lado direito do barco, um pouco à frente.
        double ax = barco.getX() + (-Math.cos(yaw)) * 2.3 + (-Math.sin(yaw)) * 0.5;
        double az = barco.getZ() + (-Math.sin(yaw)) * 2.3 + Math.cos(yaw) * 0.5;
        double ay = barco.getY() + (voar ? 1.8 + Math.sin(tickCount * 0.15) * 0.3 : 0.0);
        double dx = ax - getX();
        double dy = ay - getY();
        double dz = az - getZ();
        if (dx * dx + dz * dz > 14 * 14) {
            teleportTo(ax, ay + 0.3, az);
            return;
        }
        double vy = voar ? Mth.clamp(dy * 0.2, -0.4, 0.4) : getDeltaMovement().y;
        setDeltaMovement(Mth.clamp(dx * 0.25, -0.7, 0.7), vy, Mth.clamp(dz * 0.25, -0.7, 0.7));
        float rumo = barco.getYRot();
        setYRot(rumo);
        yBodyRot = rumo;
        setYHeadRot(rumo);
        if (random.nextInt(160) == 0) {
            falar(Falas.sortear(random, "Sou mais rápido que o seu barco", "Joga um pão, capitão", "Olha eu aqui, olha eu aqui"));
        }
    }

    // ---------- fuga (miniEvents) ----------

    private static boolean livre(Level level, BlockPos pos) {
        return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }

    /** Um ponto onde o ganso cabe em pé, perto da altura dada. */
    private BlockPos pontoNoChao(Level level, int x, int y0, int z) {
        for (int dy = 3; dy >= -4; dy--) {
            BlockPos pos = new BlockPos(x, y0 + dy, z);
            if (livre(level, pos) && livre(level, pos.above()) && !livre(level, pos.below())
                    && level.getFluidState(pos).isEmpty()) {
                return pos;
            }
        }
        return null;
    }

    /** Teleporte que nunca cai dentro de parede: escolhe o ponto livre mais longe do centro. */
    public void teleportSeguro(Vec3 centro, int raio) {
        BlockPos melhor = null;
        double distancia = -1;
        for (int i = 0; i < 24; i++) {
            BlockPos pos = pontoNoChao(level(), Mth.floor(centro.x) + random.nextInt(raio * 2 + 1) - raio,
                    Mth.floor(centro.y), Mth.floor(centro.z) + random.nextInt(raio * 2 + 1) - raio);
            if (pos != null) {
                double d = pos.distToCenterSqr(centro.x, centro.y, centro.z);
                if (d > distancia) {
                    distancia = d;
                    melhor = pos;
                }
            }
        }
        if (melhor != null) {
            teleportTo(melhor.getX() + 0.5, melhor.getY(), melhor.getZ() + 0.5);
        } else {
            teleportTo(centro.x, centro.y + 0.2, centro.z);
        }
        setDeltaMovement(Vec3.ZERO);
    }

    /** Foge de verdade: escolhe um destino livre e longe, e dá um arranco quando o jogador chega perto. */
    public void fugirDe(Entity ameaca, double velocidade) {
        Level level = level();
        if (esquiva > 0) {
            esquiva--;
        }
        if (distanceToSqr(ameaca) < 9 && onGround() && esquiva == 0) {
            Vec3 fora = position().subtract(ameaca.position()).multiply(1, 0, 1);
            fora = fora.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : fora.normalize();
            setDeltaMovement(fora.x * 0.75, 0.42, fora.z * 0.75);
            esquiva = 22;
            quack();
        }
        if (!getNavigation().isDone() && tickCount % 10 != 0) {
            return;
        }
        BlockPos melhor = null;
        double melhorDist = -1;
        for (int i = 0; i < 10; i++) {
            BlockPos pos = pontoNoChao(level, Mth.floor(getX()) + random.nextInt(21) - 10,
                    Mth.floor(getY()), Mth.floor(getZ()) + random.nextInt(21) - 10);
            if (pos == null) {
                continue;
            }
            double d = pos.distToCenterSqr(ameaca.getX(), ameaca.getY(), ameaca.getZ());
            if (d > melhorDist && getNavigation().createPath(pos, 0) != null) {
                melhorDist = d;
                melhor = pos;
            }
        }
        if (melhor != null) {
            getNavigation().moveTo(melhor.getX() + 0.5, melhor.getY(), melhor.getZ() + 0.5, velocidade);
        }
    }

    // ---------- roubo ----------

    public boolean bicoLivre() {
        return getMainHandItem().isEmpty();
    }

    /** Pega a pilha de um espaço do inventário, leva no bico e foge. */
    public boolean roubar(ServerPlayer p, int slot) {
        if (!bicoLivre() || p.getInventory().getItem(slot).isEmpty()) {
            return false;
        }
        ItemStack item = p.getInventory().getItem(slot).copy();
        p.getInventory().setItem(slot, ItemStack.EMPTY);
        pegarNoBico(item);
        return true;
    }

    public void pegarNoBico(ItemStack item) {
        setItemSlot(EquipmentSlot.MAINHAND, item);
        fugindo = 140;
        quack();
    }

    public void comer(ItemStack comida) {
        setItemSlot(EquipmentSlot.MAINHAND, comida);
        comendo = 80;
        quack();
    }

    private void mastigar(ServerLevel level) {
        ItemStack comida = getMainHandItem();
        if (comida.isEmpty()) {
            comendo = 0;
            return;
        }
        comendo--;
        if (comendo % 8 == 0) {
            level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, comida.copy()),
                    getX(), getY() + 0.9, getZ(), 8, 0.2, 0.1, 0.2, 0.05);
            som(GansoMod.COMER, 1.0F);
        }
        if (comendo == 0) {
            setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            falar(Falas.sortear(random, "Estava ótimo. Faltou sal", "Obrigado pelo lanche", "Burp. Digo"));
        }
    }

    private void fugir(ServerPlayer p) {
        fugindo--;
        fugirDe(p, 1.9);
        if (fugindo == 0 || distanceToSqr(p) > 18 * 18) {
            fugindo = 0;
            soltarItem();
        }
    }

    public void soltarItem() {
        ItemStack item = getMainHandItem();
        if (item.isEmpty() || !(level() instanceof ServerLevel level)) {
            return;
        }
        ItemEntity solto = new ItemEntity(level, getX(), getY() + 0.5, getZ(), item.copy());
        solto.setPickUpDelay(30);
        solto.setUnlimitedLifetime(); // não some com o tempo
        level.addFreshEntity(solto);
        setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        comendo = 0;
        fugindo = 0;
    }

    // ---------- pulo na cara ----------

    public void pularNaCara(ServerPlayer p) {
        naCara = 120;
        golpes = 0;
        setNoGravity(true);
        titulo(p, "QUACK QUACK", "bata 3 vezes pra me tirar");
        Travessuras.cegar(p, 40);
    }

    private void ficarNaCara(ServerPlayer p) {
        naCara--;
        Vec3 frente = p.getEyePosition().add(p.getLookAngle().scale(0.3));
        setPos(frente.x, frente.y - 0.8, frente.z);
        setDeltaMovement(Vec3.ZERO);
        setYRot(p.getYRot() + 180.0F);
        setYHeadRot(p.getYRot() + 180.0F);
        // Agarrado de verdade: cega e atrapalha o andar enquanto estiver lá.
        if (naCara % 15 == 0) {
            Travessuras.cegar(p, 40);
            p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 1, false, false));
        }
        if (naCara % 10 == 0) {
            quack();
        }
        if (naCara == 0) {
            soltarDaCara(p);
        }
    }

    private void soltarDaCara(ServerPlayer p) {
        naCara = 0;
        setNoGravity(false);
        p.removeEffect(MobEffects.BLINDNESS);
    }

    private void desagarrar(ServerPlayer p) {
        soltarDaCara(p);
        Vec3 fora = position().subtract(p.position()).multiply(1, 0, 1);
        fora = fora.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : fora.normalize();
        setDeltaMovement(fora.x * 0.8, 0.4, fora.z * 0.8);
        proximaTravessura = tempo(100);
        falar(Falas.sortear(random, "Ai! Eu volto", "Tá, tá, saí. Por enquanto", "Violência contra ave!"));
    }

    // ---------- sequestro pela cabeça ----------

    /** Agarra o jogador pela cabeça e voa com ele para longe. Só ao ar livre na superfície. */
    public boolean agarrarCabeca(ServerLevel level, ServerPlayer p) {
        if (!Config.get().headGrab || voo > 0 || p.isPassenger() || level.dimension() != Level.OVERWORLD
                || !level.canSeeSky(p.blockPosition().above())) {
            return false;
        }
        ejectPassengers();
        soltarItem();
        modoBarco = -1;
        getNavigation().stop();
        setNoGravity(true);
        teleportTo(p.getX(), p.getY() + 1.9, p.getZ());
        if (!p.startRiding(this, true, true)) {
            setNoGravity(false);
            return false;
        }
        double angulo = random.nextDouble() * Math.PI * 2;
        vooDir = new Vec3(Math.cos(angulo), 0, Math.sin(angulo));
        vooY0 = p.getY();
        voo = 220 + random.nextInt(140);
        vooTick = 0;
        vooMin = 120;
        vooExtra = 0;
        titulo(p, "QUACK QUACK!", "o ganso te pegou pela cabeça");
        falar(Falas.sortear(random, "Vamos passear!", "Você vem comigo", "Agarrei. Não solto"));
        return true;
    }

    private void voar(ServerLevel level, ServerPlayer p) {
        voo--;
        vooTick++;
        if (p.getVehicle() != this) {
            // Só consegue se soltar depois de 6 segundos. Antes disso, ele agarra de novo.
            if (voo > 0 && vooTick <= vooMin) {
                teleportTo(p.getX(), p.getY() + 1.9, p.getZ());
                p.startRiding(this, true, true);
            } else {
                soltarNoAr(p);
                return;
            }
        }
        if (voo <= 0) {
            // Não solta em cima de lava ou do vazio.
            if (!chaoSeguro(level, p) && vooExtra++ < 10) {
                voo = 20;
            } else {
                soltarNoAr(p);
                return;
            }
        }
        // Altura segura: mais ou menos 7 blocos acima do terreno à frente.
        double ax = getX() + vooDir.x * 6;
        double az = getZ() + vooDir.z * 6;
        int chao = level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(ax), Mth.floor(az));
        double alvoY = Math.min(Math.max(chao + 7.5, vooY0 + 5), level.getMaxY() - 3);
        double vy = Mth.clamp((alvoY - getY()) * 0.15, -0.3, 0.5);
        setDeltaMovement(vooDir.x * 0.3, vy, vooDir.z * 0.3);
        float rumo = (float) Math.toDegrees(Math.atan2(-vooDir.x, vooDir.z));
        setYRot(rumo);
        yBodyRot = rumo;
        setYHeadRot(rumo);
        if (vooTick % 30 == 0) {
            quack();
        }
        if (vooTick % 90 == 0) {
            falar(Falas.sortear(random, "Vista bonita, né?", "Não olha pra baixo", "Quase lá. Mentira"));
        }
    }

    private boolean chaoSeguro(ServerLevel level, ServerPlayer p) {
        for (int y = p.getBlockY(); y > p.getBlockY() - 24 && y > level.getMinY(); y--) {
            BlockPos pos = new BlockPos(p.getBlockX(), y, p.getBlockZ());
            var fluido = level.getFluidState(pos);
            if (!fluido.isEmpty()) {
                return fluido.is(FluidTags.WATER);
            }
            if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    private void soltarNoAr(ServerPlayer p) {
        voo = 0;
        ejectPassengers();
        setNoGravity(false);
        p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 200, 0, false, false));
        p.resetFallDistance();
        proximaTravessura = tempo(400);
        falar(Falas.sortear(random, "Soltei! Boa sorte voltando", "Chegamos. Pode me agradecer", "Ops. Caiu"));
    }

    private void abortarVoo() {
        if (voo > 0) {
            voo = 0;
            ejectPassengers();
            setNoGravity(false);
        }
        if (naCara > 0) {
            naCara = 0;
            setNoGravity(false);
        }
    }

    // ---------- barulho e interface ----------

    public void quack() {
        som(GansoMod.QUACK, 0.9F + random.nextFloat() * 0.2F);
    }

    public void som(SoundEvent som, float tom) {
        level().playSound(null, getX(), getY(), getZ(), som, SoundSource.NEUTRAL, 1.2F, tom);
    }

    /** Chat só para o alvo e quem está por perto (ou todos, se a config mandar). */
    public void falar(String chave, Object... args) {
        falar(L.t(chave, args));
    }

    public void falar(Component texto) {
        if (level() instanceof ServerLevel level) {
            Component msg = L.t("<%s> %s, quack quack", nome(), texto);
            Config c = Config.get();
            double raio = (double) c.chatRadius * c.chatRadius;
            for (ServerPlayer sp : level.players()) {
                if (c.globalChat || sp.getUUID().equals(dono) || distanceToSqr(sp) < raio) {
                    sp.sendSystemMessage(msg);
                }
            }
        }
        quack();
    }

    public static void titulo(ServerPlayer p, String grande, String pequeno) {
        p.connection.send(new ClientboundSetTitlesAnimationPacket(3, 30, 8));
        p.connection.send(new ClientboundSetSubtitleTextPacket(L.tx(pequeno)));
        p.connection.send(new ClientboundSetTitleTextPacket(L.tx(grande)));
    }

    public static void empurrar(ServerPlayer p, double forca) {
        double angulo = Math.random() * Math.PI * 2;
        p.push(Math.cos(angulo) * forca, 0.25, Math.sin(angulo) * forca);
        p.hurtMarked = true;
    }

    public void responder(Component texto) {
        resposta = texto;
        respostaEm = 40;
    }

    public boolean ouvir(ServerPlayer p, String texto) {
        return evento != null && evento.ouvir(p, texto);
    }

    public void cantar() {
        serenata = 140;
    }

    /** Pedido de trégua do jogador: 1 minuto de paz, com recarga de 5 minutos. */
    public boolean pedirPaz() {
        if (pazRecarga > 0 || voo > 0 || naCara > 0) {
            return false;
        }
        cancelarEvento();
        soltarItem();
        ejectPassengers();
        paz = 1200;
        pazRecarga = 6000;
        falar("Tá bom, tá bom. Um minuto de paz");
        return true;
    }

    // ---------- jockey ----------

    public void carregar(Mob mob) {
        if (mob.startRiding(this, true, true)) {
            jockey = 400;
        }
    }

    // ---------- eventos ----------

    public boolean iniciarEvento(Minievento.Tipo tipo) {
        if (evento != null || voo > 0 || !(level() instanceof ServerLevel level)) {
            return false;
        }
        ServerPlayer p = alvo(level);
        if (p == null || p.level() != level) {
            return false;
        }
        soltarItem();
        stopRiding();
        ejectPassengers();
        modoBarco = -1;
        naCara = 0;
        setNoGravity(false);
        getNavigation().stop();
        if (tipo == null) {
            Minievento.Tipo[] tipos = Minievento.Tipo.values();
            tipo = tipos[random.nextInt(tipos.length)];
        }
        evento = new Minievento(this, p, tipo);
        return true;
    }

    public void premiar(ServerPlayer p, ItemStack premio) {
        paz = 2400;
        if (!p.getInventory().add(premio)) {
            p.drop(premio, false);
        }
        falar("Tá, você ganhou. Dois minutos de paz. Aproveite");
    }

    public void punir(ServerPlayer p) {
        falar("Perdeu! Agora aguenta");
        pularNaCara(p);
        proximaTravessura = 60;
    }

    /** Um ponto próximo onde o ganso cabe de pé, a mais de 8 blocos do centro. */
    public BlockPos acharEsconderijo(BlockPos centro) {
        java.util.List<BlockPos> bons = new java.util.ArrayList<>();
        for (int i = 0; i < 200 && bons.size() < 10; i++) {
            BlockPos pos = pontoNoChao(level(), centro.getX() + random.nextInt(33) - 16, centro.getY(),
                    centro.getZ() + random.nextInt(33) - 16);
            if (pos != null && pos.distSqr(centro) > 64) {
                bons.add(pos);
            }
        }
        return bons.isEmpty() ? null : bons.get(random.nextInt(bons.size()));
    }
}
