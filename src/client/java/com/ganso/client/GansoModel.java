package com.ganso.client;

import com.ganso.GansoMod;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/** A galinha, esticada até virar ganso: pescoço comprido, bico laranja e cara de poucos amigos. */
public class GansoModel extends EntityModel<GansoRenderState> {
    public static final ModelLayerLocation CAMADA = new ModelLayerLocation(GansoMod.id("ganso"), "main");
    private final ModelPart pescoco;
    private final ModelPart cabeca;
    private final ModelPart asaDireita;
    private final ModelPart asaEsquerda;
    private final ModelPart pernaDireita;
    private final ModelPart pernaEsquerda;

    public GansoModel(ModelPart raiz) {
        super(raiz);
        pescoco = raiz.getChild("pescoco");
        cabeca = pescoco.getChild("cabeca");
        asaDireita = raiz.getChild("asa_direita");
        asaEsquerda = raiz.getChild("asa_esquerda");
        pernaDireita = raiz.getChild("perna_direita");
        pernaEsquerda = raiz.getChild("perna_esquerda");
    }

    public static LayerDefinition criar() {
        MeshDefinition malha = new MeshDefinition();
        PartDefinition raiz = malha.getRoot();
        raiz.addOrReplaceChild("corpo", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4F, -3F, -5F, 8F, 6F, 10F)
                .texOffs(36, 0).addBox(-2F, -3F, 5F, 4F, 3F, 3F), PartPose.offset(0.0F, 16.0F, 0.0F));
        PartDefinition pescoco = raiz.addOrReplaceChild("pescoco", CubeListBuilder.create()
                .texOffs(20, 16).addBox(-1.5F, -9F, -2F, 3F, 10F, 3F), PartPose.offset(0.0F, 15.0F, -4.0F));
        pescoco.addOrReplaceChild("cabeca", CubeListBuilder.create()
                .texOffs(32, 16).addBox(-2F, -3F, -3F, 4F, 4F, 5F)
                .texOffs(32, 26).addBox(-1.5F, -1F, -6F, 3F, 2F, 3F)
                .texOffs(44, 26).addBox(-1F, -2F, -4F, 2F, 1F, 1F), PartPose.offset(0.0F, -9.0F, -0.5F));
        raiz.addOrReplaceChild("asa_direita", CubeListBuilder.create()
                .texOffs(0, 16).addBox(0F, -2F, -4F, 1F, 4F, 8F), PartPose.offset(-5.0F, 16.0F, 0.0F));
        raiz.addOrReplaceChild("asa_esquerda", CubeListBuilder.create()
                .texOffs(0, 16).addBox(0F, -2F, -4F, 1F, 4F, 8F), PartPose.offset(4.0F, 16.0F, 0.0F));
        for (String lado : new String[] {"perna_direita", "perna_esquerda"}) {
            raiz.addOrReplaceChild(lado, CubeListBuilder.create()
                    .texOffs(52, 0).addBox(-0.5F, 0F, -0.5F, 1F, 4F, 1F)
                    .texOffs(32, 32).addBox(-1.5F, 4F, -2.5F, 3F, 1F, 3F),
                    PartPose.offset(lado.equals("perna_direita") ? -2.0F : 2.0F, 19.0F, 1.0F));
        }
        return LayerDefinition.create(malha, 64, 64);
    }

    @Override
    public void setupAnim(GansoRenderState state) {
        super.setupAnim(state);
        float passo = state.walkAnimationPos * 0.6662F;
        float forca = state.walkAnimationSpeed;
        pernaDireita.xRot = Mth.cos(passo) * 1.4F * forca;
        pernaEsquerda.xRot = Mth.cos(passo + Mth.PI) * 1.4F * forca;
        cabeca.xRot = state.xRot * Mth.DEG_TO_RAD;
        cabeca.yRot = state.yRot * Mth.DEG_TO_RAD;
        // correndo, estica o pescoço pra frente em modo de ataque
        float ataque = Mth.clamp(forca, 0.0F, 1.0F) * 0.9F;
        pescoco.xRot = ataque;
        cabeca.xRot -= ataque;
        // asas abertas quando corre
        float bater = forca > 0.6F ? (Mth.sin(state.ageInTicks * 1.2F) + 1.0F) * 0.6F : 0.0F;
        asaDireita.zRot = bater;
        asaEsquerda.zRot = -bater;
    }

    /** Leva a matriz de desenho até a ponta do bico. */
    public void irAteBico(PoseStack pose) {
        pescoco.translateAndRotate(pose);
        cabeca.translateAndRotate(pose);
        pose.translate(0.0F, 0.03F, -0.38F);
    }
}
