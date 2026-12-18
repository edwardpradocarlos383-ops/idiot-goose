package com.ganso;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public final class Falas {
    private static final String[] ALEATORIAS = {
            "Eu não fiz nada. Ainda",
            "Você joga assim de propósito?",
            "Bonita casa. Seria uma pena se um ganso morasse nela",
            "Estou te ajudando. Do meu jeito",
            "Já pensou em desistir? Só curiosidade",
            "Dizem que gansos são fofos. Quem disse foi um ganso",
            "Seu inventário está muito organizado. Isso me ofende",
            "Hoje acordei com vontade de ser inconveniente. Como ontem",
            "Pode continuar, estou só julgando",
            "Meu advogado é uma galinha e ela disse que posso",
            "Eu sou imortal e escolhi gastar isso com você",
            "Você viu aquilo? Nem eu",
            "Reclame com a gerência. A gerência sou eu"
    };

    public static String sortear(RandomSource random, String... opcoes) {
        return opcoes[random.nextInt(opcoes.length)];
    }

    /** Fala que combina com o que o jogador está fazendo. */
    public static String paraSituacao(ServerPlayer p, RandomSource r) {
        ServerLevel level = (ServerLevel) p.level();
        ItemStack mao = p.getMainHandItem();
        if (r.nextInt(3) != 0) {
            if (p.getHealth() <= 8.0F) return sortear(r, "Pouca vida, hein? Que pena. Enfim", "Quer um abraço ou um empurrão?");
            if (p.getFoodData().getFoodLevel() <= 8) return sortear(r, "Está com fome? Eu também, e eu chego primeiro", "Essa barriga roncando está atrapalhando meu sossego");
            if (p.isSleeping()) return sortear(r, "Dormindo? Agora? Que falta de consideração", "ACORDA");
            if (p.isInWater()) return sortear(r, "Nadando desse jeito? Um pato teria vergonha", "A água é minha. Saia");
            if (level.dimension() == Level.NETHER) return sortear(r, "Lugar quentinho. Se eu virar assado, a culpa é sua", "Você me trouxe pro Nether. Vai ter volta");
            if (p.getY() < 30 && level.dimension() == Level.OVERWORLD) return sortear(r, "Cavando de novo? Os diamantes se esconderam de você", "Escuro aqui. Cuidado com o ganso");
            if (mao.is(ItemTags.PICKAXES)) return sortear(r, "Quebra pedra, quebra pedra... que vida emocionante", "Essa picareta ficaria linda no meu bico");
            if (mao.is(ItemTags.SWORDS)) return sortear(r, "Uma espada? Pra mim? Que fofo, eu não morro", "Largue isso antes que eu largue por você");
            if (p.getArmorValue() == 0) return sortear(r, "Sem armadura? Corajoso. Ou distraído", "Belo figurino de quem vai morrer cedo");
            if (level.isRaining() && level.canSeeSky(p.blockPosition())) return sortear(r, "Chuva! Dia perfeito pra molhar sua paciência");
            if (level.dimension() == Level.OVERWORLD && level.isDarkOutside() && level.canSeeSky(p.blockPosition())) return sortear(r, "Está de noite. Ouvi um zumbido. Fui eu que chamei", "Vai dormir. Brincadeira, não vai não");
        }
        return sortear(r, ALEATORIAS);
    }
}
