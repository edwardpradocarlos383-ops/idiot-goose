package com.ganso;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class Travessuras {
    private static final EquipmentSlot[] ARMADURA = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };

    public static void cegar(ServerPlayer p, int ticks) {
        p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, ticks, 0, false, false));
    }

    /** Sorteia travessuras até uma delas ser possível na situação atual. */
    public static void aprontar(Ganso g, ServerLevel level, ServerPlayer p) {
        RandomSource r = g.getRandom();
        for (int tentativa = 0; tentativa < 20; tentativa++) {
            if (tentar(r.nextInt(38), g, level, p)) {
                return;
            }
        }
        Ganso.empurrar(p, 0.8);
        g.quack();
    }

    private static boolean tentar(int qual, Ganso g, ServerLevel level, ServerPlayer p) {
        RandomSource r = g.getRandom();
        Inventory inv = p.getInventory();
        switch (qual) {
            case 0 -> { // roubar item qualquer
                List<Integer> cheios = new ArrayList<>();
                for (int i = 0; i < 36; i++) {
                    if (!inv.getItem(i).isEmpty()) cheios.add(i);
                }
                if (cheios.isEmpty() || !g.roubar(p, cheios.get(r.nextInt(cheios.size())))) return false;
                g.falar("Achado não é roubado");
            }
            case 1 -> { // roubar armadura
                List<EquipmentSlot> vestidas = new ArrayList<>();
                for (EquipmentSlot s : ARMADURA) {
                    if (!p.getItemBySlot(s).isEmpty()) vestidas.add(s);
                }
                if (!Config.get().stealArmor || vestidas.isEmpty() || !g.bicoLivre()) return false;
                EquipmentSlot slot = vestidas.get(r.nextInt(vestidas.size()));
                ItemStack peca = p.getItemBySlot(slot).copy();
                p.setItemSlot(slot, ItemStack.EMPTY);
                g.pegarNoBico(peca);
                g.falar("Essa peça combina mais comigo");
            }
            case 2 -> { // roubar e comer comida
                if (!g.bicoLivre()) return false;
                for (int i = 0; i < 36; i++) {
                    if (inv.getItem(i).has(DataComponents.FOOD)) {
                        g.comer(inv.removeItem(i, 1));
                        g.falar("Isso aqui era seu? Era");
                        return true;
                    }
                }
                return false;
            }
            case 3 -> { // trocar dois espaços da barra
                int a = r.nextInt(9);
                int b = (a + 1 + r.nextInt(8)) % 9;
                ItemStack um = inv.getItem(a).copy();
                ItemStack dois = inv.getItem(b).copy();
                if (um.isEmpty() && dois.isEmpty()) return false;
                inv.setItem(a, dois);
                inv.setItem(b, um);
                g.quack();
            }
            case 4 -> { // mudar o item selecionado
                int novo = (inv.getSelectedSlot() + 1 + r.nextInt(8)) % 9;
                inv.setSelectedSlot(novo);
                p.connection.send(new ClientboundSetHeldSlotPacket(novo));
                g.quack();
            }
            case 5 -> g.pularNaCara(p);
            case 6 -> {
                Ganso.empurrar(p, 1.1);
                g.falar(Falas.sortear(r, "Opa, foi sem querer querendo", "Sai da frente", "Tropeçou?"));
            }
            case 7 -> { // pegar item do chão
                if (!g.bicoLivre()) return false;
                List<ItemEntity> chao = level.getEntitiesOfClass(ItemEntity.class, g.getBoundingBox().inflate(10), ItemEntity::isAlive);
                if (chao.isEmpty()) return false;
                ItemEntity alvo = chao.get(r.nextInt(chao.size()));
                ItemStack item = alvo.getItem().copy();
                alvo.discard();
                g.teleportTo(alvo.getX(), alvo.getY(), alvo.getZ());
                g.pegarNoBico(item);
                g.falar("Caiu no chão, é do ganso");
            }
            case 8 -> { // chamar um monstro e dar carona
                if (level.getDifficulty() == Difficulty.PEACEFUL || !g.getPassengers().isEmpty()) return false;
                List<Monster> perto = level.getEntitiesOfClass(Monster.class, g.getBoundingBox().inflate(20),
                        m -> m.isAlive() && !m.isPassenger() && m.getBbWidth() < 1.5F && m.getBbHeight() < 2.5F
                                && m.getType() != EntityType.CREEPER);
                Monster mob = perto.isEmpty() ? null : perto.get(r.nextInt(perto.size()));
                if (mob == null) {
                    mob = EntityType.ZOMBIE.create(level, EntitySpawnReason.MOB_SUMMONED);
                    if (mob == null) return false;
                    mob.snapTo(g.getX(), g.getY(), g.getZ(), g.getYRot(), 0.0F);
                    level.addFreshEntity(mob);
                }
                mob.setTarget(p);
                g.carregar(mob);
                g.falar("Trouxe um amigo pra te conhecer");
            }
            case 9 -> { // susto
                g.teleportSeguro(p.position(), 3);
                g.som(GansoMod.CREEPER, 1.0F);
            }
            case 10 -> { // fechar baú/forno/mesa
                if (p.containerMenu == p.inventoryMenu) return false;
                p.closeContainer();
                g.falar("Chega de mexer nisso");
            }
            case 11 -> { // acordar
                if (!p.isSleeping()) return false;
                p.stopSleepInBed(true, true);
                g.falar("BOM DIA");
            }
            case 12 -> { // arrancar do barco, cavalo, carrinho
                if (!p.isPassenger()) return false;
                p.stopRiding();
                g.falar("Sem carona pra você");
            }
            case 13 -> { // presente inútil
                ItemStack presente = new ItemStack(Items.EGG);
                presente.set(DataComponents.CUSTOM_NAME, L.t("Presente (não é)"));
                g.spawnAtLocation(level, presente);
                g.falar("Fiz isso pra você. Literalmente");
            }
            case 14 -> {
                return false;
            }
            case 15 -> { // vira o jogador de costas
                p.teleportTo(level, p.getX(), p.getY(), p.getZ(), Set.of(), p.getYRot() + 180.0F, p.getXRot(), true);
                g.falar("Olha ali! Não era nada");
            }
            case 16 -> { // abóbora na cabeça
                if (!p.getItemBySlot(EquipmentSlot.HEAD).isEmpty()) return false;
                p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.CARVED_PUMPKIN));
                g.falar("Ficou bem melhor assim");
            }
            case 17 -> { // morde o pé
                p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 80, 2, false, false));
                g.falar("Peguei seu pé. Não solto");
            }
            case 18 -> { // dedura as coordenadas
                g.falar("Atenção: %s está por volta de X %s, Z %s. Podem visitar", p.getName(),
                        Math.round(p.getBlockX() / 100.0) * 100, Math.round(p.getBlockZ() / 100.0) * 100);
            }
            case 19 -> { // barulhos falsos
                if (r.nextBoolean()) {
                    g.som(GansoMod.QUEBROU, 1.0F);
                    g.falar("Ih, o que foi que quebrou?");
                } else {
                    g.som(GansoMod.TNT, 1.0F);
                }
            }
            case 20 -> { // serenata
                g.cantar();
                g.falar("Agora vou cantar a minha música favorita");
            }
            case 21 -> { // troca as mãos
                ItemStack mao = p.getItemBySlot(EquipmentSlot.MAINHAND).copy();
                ItemStack outra = p.getItemBySlot(EquipmentSlot.OFFHAND).copy();
                if (mao.isEmpty() && outra.isEmpty()) return false;
                p.setItemSlot(EquipmentSlot.MAINHAND, outra);
                p.setItemSlot(EquipmentSlot.OFFHAND, mao);
                g.falar("Agora você é canhoto");
            }
            case 22 -> { // gira a barra inteira
                boolean vazia = true;
                for (int i = 0; i < 9; i++) {
                    if (!inv.getItem(i).isEmpty()) vazia = false;
                }
                if (vazia) return false;
                ItemStack ultimo = inv.getItem(8).copy();
                for (int i = 8; i > 0; i--) {
                    inv.setItem(i, inv.getItem(i - 1).copy());
                }
                inv.setItem(0, ultimo);
                g.quack();
            }
            case 23 -> { // balão (queda lenta evita dano)
                if (p.isPassenger() || p.isInWater() || p.isInLava() || p.isCreative()) return false;
                p.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 30, 1, false, false));
                p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 200, 0, false, false));
                g.falar("Voa, passarinho");
            }
            case 24 -> {
                p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 100, 0, false, false));
                g.falar("Quem apagou a luz? Fui eu");
            }
            case 25 -> {
                p.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 120, 0, false, false));
                g.falar("Rodei você. De nada");
            }
            case 26 -> { // susto na tela
                Ganso.titulo(p, Falas.sortear(r, "§cVocê morreu!", "§cCREEPER ATRÁS!", "§eInventário apagado"), "...brincadeira");
                g.quack();
            }
            case 27 -> level.getServer().getPlayerList().broadcastSystemMessage(L.t(
                    "§e%s entrou no jogo", L.t(Falas.sortear(r, "Herobrine", "OutroGanso", "SuaMae_PediuPraSair"))), false);
            case 28 -> { // grasnados vindos de todo lado
                for (int i = 0; i < 6; i++) {
                    level.playSound(null, p.getX() + r.nextInt(13) - 6, p.getY(), p.getZ() + r.nextInt(13) - 6,
                            GansoMod.QUACK, net.minecraft.sounds.SoundSource.NEUTRAL, 1.0F, 0.6F + r.nextFloat());
                }
                g.falar("Chamei a família toda");
            }
            case 29, 30 -> { // pega pela cabeça e leva embora
                if (!g.agarrarCabeca(level, p)) return false;
            }
            case 31 -> {
                p.addEffect(new MobEffectInstance(MobEffects.GLOWING, 200, 0, false, false));
                g.falar("Holofote em você! Todo mundo vê");
            }
            case 32 -> {
                if (p.isCreative() || p.getFoodData().getFoodLevel() <= 6) return false;
                p.addEffect(new MobEffectInstance(MobEffects.HUNGER, 300, 1, false, false));
                g.falar("Dei uma bicada na sua barriga. Ela esvaziou");
            }
            case 33 -> {
                p.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, 300, 1, false, false));
                g.falar("Sua ferramenta ficou com preguiça");
            }
            case 34 -> { // olha o avião
                p.teleportTo(level, p.getX(), p.getY(), p.getZ(), Set.of(), p.getYRot(), -90.0F, true);
                g.falar("Olha o avião! Não tinha avião nenhum");
            }
            case 35 -> { // bagunça sutil na mochila
                int a = 9 + r.nextInt(27);
                int b = 9 + r.nextInt(27);
                ItemStack um = inv.getItem(a).copy();
                ItemStack dois = inv.getItem(b).copy();
                if (a == b || (um.isEmpty() && dois.isEmpty())) return false;
                inv.setItem(a, dois);
                inv.setItem(b, um);
                g.quack();
            }
            case 36 -> { // escorrega e larga o item da mão
                int slot = inv.getSelectedSlot();
                ItemStack mao = inv.getItem(slot).copy();
                if (mao.isEmpty()) return false;
                inv.setItem(slot, ItemStack.EMPTY);
                p.drop(mao, false);
                g.falar("Escorregou? Escorregou");
            }
            case 37 -> { // barulhos de longe
                g.som(switch (r.nextInt(3)) {
                    case 0 -> GansoMod.CAVE;
                    case 1 -> GansoMod.ZUMBI;
                    default -> GansoMod.PORTA;
                }, 0.8F + r.nextFloat() * 0.4F);
            }
            default -> {
                return false;
            }
        }
        return true;
    }
}
