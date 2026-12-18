package com.ganso;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * Textos traduzíveis. O texto em português é a própria chave; o idioma do jogador escolhe a versão:
 * en_us.json (inglês, também usado para qualquer idioma sem tradução) e pt_br.json.
 * Cada jogador vê o mod no idioma do seu próprio jogo.
 */
public final class L {
    public static MutableComponent t(String chave, Object... args) {
        return Component.translatableWithFallback(chave, chave, args);
    }

    public static Component tx(String chave) {
        return chave.isEmpty() ? Component.empty() : t(chave);
    }

    private L() {
    }
}
