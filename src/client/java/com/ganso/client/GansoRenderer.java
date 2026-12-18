package com.ganso.client;

import com.ganso.Ganso;
import com.ganso.GansoMod;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;

public class GansoRenderer extends MobRenderer<Ganso, GansoRenderState, GansoModel> {
    private static final Identifier TEXTURA = GansoMod.id("textures/entity/ganso.png");
    private final ItemModelResolver itens;

    public GansoRenderer(EntityRendererProvider.Context context) {
        super(context, new GansoModel(context.bakeLayer(GansoModel.CAMADA)), 0.4F);
        itens = context.getItemModelResolver();
        addLayer(new ItemNoBicoLayer(this));
    }

    @Override
    public GansoRenderState createRenderState() {
        return new GansoRenderState();
    }

    @Override
    public void extractRenderState(Ganso ganso, GansoRenderState state, float parcial) {
        super.extractRenderState(ganso, state, parcial);
        itens.updateForLiving(state.noBico, ganso.getMainHandItem(), ItemDisplayContext.GROUND, ganso);
    }

    @Override
    public Identifier getTextureLocation(GansoRenderState state) {
        return TEXTURA;
    }
}
