package com.ganso.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;

/** Desenha o item roubado atravessado no bico, como a raposa. */
public class ItemNoBicoLayer extends RenderLayer<GansoRenderState, GansoModel> {
    public ItemNoBicoLayer(RenderLayerParent<GansoRenderState, GansoModel> parent) {
        super(parent);
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector coletor, int luz, GansoRenderState state, float yRot, float xRot) {
        if (state.noBico.isEmpty()) {
            return;
        }
        pose.pushPose();
        getParentModel().irAteBico(pose);
        pose.mulPose(Axis.XP.rotationDegrees(90.0F));
        state.noBico.submit(pose, coletor, luz, OverlayTexture.NO_OVERLAY, state.outlineColor);
        pose.popPose();
    }
}
