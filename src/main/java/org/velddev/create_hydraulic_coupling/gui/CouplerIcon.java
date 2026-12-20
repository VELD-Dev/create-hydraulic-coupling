package org.velddev.create_hydraulic_coupling.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.foundation.gui.AllIcons;
import net.createmod.catnip.theme.Color;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import org.velddev.create_hydraulic_coupling.Main;

/**
 * An icon from this mod's own atlas, usable wherever Create expects an {@link AllIcons} (e.g. the options of a
 * value box). Create's {@code AllIcons} always draws from Create's atlas: this subclass replaces its three drawing
 * methods with the same code pointed at {@link #ATLAS}.
 * <p>
 * Atlas: {@code assets/create_hydraulic_coupling/textures/gui/icons.png}, a row of 16x16 icons. Keep pixels fully
 * opaque or fully transparent (the in-world value box draws them with the text render type).
 */
public class CouplerIcon extends AllIcons {

    public static final ResourceLocation ATLAS = ResourceLocation.fromNamespaceAndPath(Main.MODID, "textures/gui/icons.png");
    /** Atlas size in pixels: update when adding icons to the PNG. */
    public static final int ATLAS_WIDTH = 64, ATLAS_HEIGHT = 16;

    public static final CouplerIcon CURVE_LINEAR = new CouplerIcon(0, 0);
    public static final CouplerIcon CURVE_EASE_IN = new CouplerIcon(1, 0);
    public static final CouplerIcon CURVE_EASE_OUT = new CouplerIcon(2, 0);
    public static final CouplerIcon CURVE_EASE_IN_OUT = new CouplerIcon(3, 0);

    private final int u, v;

    /** Column and row of the icon in the atlas, in 16 px cells. */
    public CouplerIcon(int column, int row) {
        super(0, 0); // position in Create's atlas: unused
        this.u = column * 16;
        this.v = row * 16;
    }

    @Override
    public void bind() {
        RenderSystem.setShaderTexture(0, ATLAS);
    }

    /** Screens (value settings panel, stencils). */
    @Override
    public void render(GuiGraphics graphics, int x, int y) {
        graphics.blit(ATLAS, x, y, 0, u, v, 16, 16, ATLAS_WIDTH, ATLAS_HEIGHT);
    }

    /** In-world value box: a 1x1 quad, as in Create's AllIcons. */
    @Override
    public void render(PoseStack ms, MultiBufferSource buffer, int color) {
        VertexConsumer builder = buffer.getBuffer(RenderType.text(ATLAS));
        Matrix4f matrix = ms.last().pose();
        Color rgb = new Color(color);
        float u1 = u / (float) ATLAS_WIDTH, u2 = (u + 16) / (float) ATLAS_WIDTH;
        float v1 = v / (float) ATLAS_HEIGHT, v2 = (v + 16) / (float) ATLAS_HEIGHT;
        vertex(builder, matrix, rgb, 0, 0, u1, v1);
        vertex(builder, matrix, rgb, 0, 1, u1, v2);
        vertex(builder, matrix, rgb, 1, 1, u2, v2);
        vertex(builder, matrix, rgb, 1, 0, u2, v1);
    }

    private static void vertex(VertexConsumer builder, Matrix4f matrix, Color rgb, float x, float y, float u, float v) {
        builder.addVertex(matrix, x, y, 0)
                .setColor(rgb.getRed(), rgb.getGreen(), rgb.getBlue(), 255)
                .setUv(u, v)
                .setLight(LightTexture.FULL_BRIGHT);
    }
}
