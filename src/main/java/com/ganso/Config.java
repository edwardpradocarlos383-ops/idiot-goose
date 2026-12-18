package com.ganso;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

/** Opções do servidor: config/ganso.json (criado sozinho na primeira vez). */
public final class Config {
    /** 1.0 = normal. 2.0 = o dobro de travessuras. 0.5 = metade. */
    public double intensity = 1.0;
    /** O ganso troca de vítima sozinho entre os jogadores online. */
    public boolean switchVictim = true;
    /** Tempo médio, em minutos, que ele fica com a mesma vítima. */
    public double switchVictimMinutes = 3.0;
    public int maxPerPlayer = 2;
    public int maxInWorld = 20;
    public boolean stealArmor = true;
    public boolean headGrab = true;
    public boolean miniEvents = true;
    /** false = o ganso só fala no chat para o alvo e quem está perto. */
    public boolean globalChat = false;
    public int chatRadius = 48;

    private static Config atual = new Config();

    public static Config get() {
        return atual;
    }

    public static void carregar() {
        Path arquivo = FabricLoader.getInstance().getConfigDir().resolve("ganso.json");
        Gson gson = new GsonBuilder().setPrettyPrinting().create();
        try {
            if (Files.exists(arquivo)) {
                try (Reader leitor = Files.newBufferedReader(arquivo)) {
                    Config lida = gson.fromJson(leitor, Config.class);
                    if (lida != null) {
                        atual = lida;
                    }
                }
            }
            atual.intensity = Math.max(0.2, Math.min(5.0, atual.intensity));
            atual.switchVictimMinutes = Math.max(0.5, Math.min(60.0, atual.switchVictimMinutes));
            atual.maxPerPlayer = Math.max(1, atual.maxPerPlayer);
            atual.chatRadius = Math.max(8, atual.chatRadius);
            Files.writeString(arquivo, gson.toJson(atual));
        } catch (Exception e) {
            System.err.println("[ganso] Could not read/write ganso.json: " + e);
        }
    }
}
