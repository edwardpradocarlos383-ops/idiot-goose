package com.ganso;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.minecraft.world.InteractionResult;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public class GansoMod implements ModInitializer {
    public static EntityType<Ganso> GANSO;
    public static SoundEvent QUACK;
    public static SoundEvent COMER;
    public static SoundEvent CREEPER;
    public static SoundEvent QUEBROU;
    public static SoundEvent TNT;
    public static SoundEvent CAVE;
    public static SoundEvent ZUMBI;
    public static SoundEvent PORTA;

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath("ganso", path);
    }

    private static SoundEvent som(String nome) {
        Identifier id = id(nome);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }

    private static String deboche(String texto) {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < texto.length(); i++) {
            char c = texto.charAt(i);
            s.append(i % 2 == 0 ? Character.toLowerCase(c) : Character.toUpperCase(c));
        }
        return s.toString();
    }

    @Override
    public void onInitialize() {
        Config.carregar();
        // O ovo do Ovo Quente não pode ser arremessado.
        UseItemCallback.EVENT.register((player, world, mao) ->
                Minievento.ehOvo(player.getItemInHand(mao)) ? InteractionResult.FAIL : InteractionResult.PASS);
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, id("ganso"));
        GANSO = Registry.register(BuiltInRegistries.ENTITY_TYPE, key,
                EntityType.Builder.of(Ganso::new, MobCategory.MISC)
                        .sized(0.6F, 1.1F)
                        .eyeHeight(1.0F)
                        .passengerAttachments(0.7F)
                        .build(key));
        FabricDefaultAttributeRegistry.register(GANSO, Ganso.atributos());
        QUACK = som("quack");
        COMER = som("comer");
        CREEPER = som("creeper");
        QUEBROU = som("quebrou");
        TNT = som("tnt");
        CAVE = som("cave");
        ZUMBI = som("zumbi");
        PORTA = som("porta");

        // Imita o que o dono escreve no chat.
        ServerMessageEvents.CHAT_MESSAGE.register((mensagem, player, params) -> {
            // Primeiro vê se é resposta de quiz ou trava-bico.
            for (Ganso g : ((ServerLevel) player.level()).getEntities(GANSO, g -> g.ehDono(player))) {
                if (g.ouvir(player, mensagem.signedContent())) {
                    return;
                }
            }
            if (player.getRandom().nextInt(3) != 0) {
                return;
            }
            for (Ganso g : ((ServerLevel) player.level()).getEntities(GANSO, g -> g.ehDono(player))) {
                g.responder(net.minecraft.network.chat.Component.literal("\"" + deboche(mensagem.signedContent()) + "\""));
                break;
            }
        });

        // Ri quando o dono morre.
        ServerLivingEntityEvents.AFTER_DEATH.register((entidade, fonte) -> {
            if (entidade instanceof ServerPlayer player) {
                for (Ganso g : ((ServerLevel) player.level()).getEntities(GANSO, g -> g.ehDono(player))) {
                    g.falar(Falas.sortear(g.getRandom(), "KKKKKKK morreu", "Eu vi tudo. Foi ridículo",
                            "Posso ficar com as suas coisas?"));
                    break;
                }
            }
        });

        CommandRegistrationCallback.EVENT.register((dispatcher, context, environment) -> Comandos.registrar(dispatcher));

        // O jogador mudou de dimensão (portal, /tp, End, respawn): o ganso foca nele aparece do lado na hora,
        // tenha ele passado pelo portal ou não.
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origem, destino) -> puxarGansos(player));
        ServerPlayerEvents.AFTER_RESPAWN.register((antigo, novo, vivo) -> puxarGansos(novo));
    }

    private static void puxarGansos(ServerPlayer player) {
        ServerLevel destino = (ServerLevel) player.level();
        for (ServerLevel nivel : destino.getServer().getAllLevels()) {
            for (Ganso g : nivel.getEntities(GANSO, g -> g.ehDono(player))) {
                g.seguirAte(player);
            }
        }
    }
}
