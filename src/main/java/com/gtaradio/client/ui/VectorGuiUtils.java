package com.gtaradio.client.ui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;

/**
 * Smooth vector GUI drawing primitives rendered via Blaze3D POSITION_COLOR meshes.
 * Always flushes GuiGraphics before issuing raw vertex draws and restores GL state in finally blocks.
 */
public final class VectorGuiUtils {
    private static final float TAU = (float) (Math.PI * 2.0);
    private static final float HALF_PI = (float) (Math.PI * 0.5);
    private static final int CORNER_SEGMENTS = 10;

    private VectorGuiUtils() {
    }

    public static void drawFilledCircle(GuiGraphics gui, float cx, float cy, float radius, int segments, int argb) {
        drawRing(gui, cx, cy, 0.0f, radius, segments, argb);
    }

    public static void drawRing(GuiGraphics gui, float cx, float cy, float innerR, float outerR, int segments, int argb) {
        if (outerR <= 0.0f || innerR >= outerR || segments < 3) {
            return;
        }
        float safeInner = Math.max(0.0f, innerR);
        float a = ((argb >> 24) & 0xFF) / 255.0f;
        float r = ((argb >> 16) & 0xFF) / 255.0f;
        float g = ((argb >> 8) & 0xFF) / 255.0f;
        float b = (argb & 0xFF) / 255.0f;

        gui.flush();
        Matrix4f mat = gui.pose().last().pose();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        try {
            BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
            for (int i = 0; i <= segments; i++) {
                float angle = TAU * i / segments;
                float cos = (float) Math.cos(angle);
                float sin = (float) Math.sin(angle);
                bb.addVertex(mat, cx + cos * outerR, cy + sin * outerR, 0).setColor(r, g, b, a);
                bb.addVertex(mat, cx + cos * safeInner, cy + sin * safeInner, 0).setColor(r, g, b, a);
            }
            BufferUploader.drawWithShader(bb.buildOrThrow());
        } finally {
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
        }
    }

    public static void drawThickLine(GuiGraphics gui, float x1, float y1, float x2, float y2, float thickness, int argb) {
        float dx = x2 - x1;
        float dy = y2 - y1;
        float len = (float) Math.hypot(dx, dy);
        if (len < 0.001f || thickness <= 0.0f) {
            return;
        }
        float nx = (-dy / len) * thickness * 0.5f;
        float ny = (dx / len) * thickness * 0.5f;

        float a = ((argb >> 24) & 0xFF) / 255.0f;
        float r = ((argb >> 16) & 0xFF) / 255.0f;
        float g = ((argb >> 8) & 0xFF) / 255.0f;
        float b = (argb & 0xFF) / 255.0f;

        gui.flush();
        Matrix4f mat = gui.pose().last().pose();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        try {
            BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
            bb.addVertex(mat, x1 + nx, y1 + ny, 0).setColor(r, g, b, a);
            bb.addVertex(mat, x1 - nx, y1 - ny, 0).setColor(r, g, b, a);
            bb.addVertex(mat, x2 + nx, y2 + ny, 0).setColor(r, g, b, a);
            bb.addVertex(mat, x2 - nx, y2 - ny, 0).setColor(r, g, b, a);
            BufferUploader.drawWithShader(bb.buildOrThrow());
        } finally {
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
        }
    }

    public static void drawTriangle(GuiGraphics gui, float x1, float y1, float x2, float y2, float x3, float y3, int argb) {
        float a = ((argb >> 24) & 0xFF) / 255.0f;
        float r = ((argb >> 16) & 0xFF) / 255.0f;
        float g = ((argb >> 8) & 0xFF) / 255.0f;
        float b = (argb & 0xFF) / 255.0f;

        gui.flush();
        Matrix4f mat = gui.pose().last().pose();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        try {
            BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
            bb.addVertex(mat, x1, y1, 0).setColor(r, g, b, a);
            bb.addVertex(mat, x2, y2, 0).setColor(r, g, b, a);
            bb.addVertex(mat, x3, y3, 0).setColor(r, g, b, a);
            BufferUploader.drawWithShader(bb.buildOrThrow());
        } finally {
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
        }
    }

    /**
     * Draws a smooth rounded rectangle with 10-segment quarter-circle corners.
     */
    public static void drawRoundedRect(GuiGraphics gui, float x, float y, float w, float h, float radius, int argb) {
        if (w <= 0.0f || h <= 0.0f) {
            return;
        }
        float rad = Math.max(0.0f, Math.min(radius, Math.min(w, h) * 0.5f));
        float cx = x + w * 0.5f;
        float cy = y + h * 0.5f;

        float a = ((argb >> 24) & 0xFF) / 255.0f;
        float r = ((argb >> 16) & 0xFF) / 255.0f;
        float g = ((argb >> 8) & 0xFF) / 255.0f;
        float b = (argb & 0xFF) / 255.0f;

        gui.flush();
        Matrix4f mat = gui.pose().last().pose();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        try {
            BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
            appendRoundedRectFan(bb, mat, x, y, w, h, rad, cx, cy, r, g, b, a);
            BufferUploader.drawWithShader(bb.buildOrThrow());
        } finally {
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
        }
    }

    /**
     * Draws a bordered rounded rectangle (outer border rounded rect + inset fill rounded rect).
     */
    public static void drawRoundedRectBordered(GuiGraphics gui, float x, float y, float w, float h,
                                               float radius, int fillArgb, int borderArgb, float borderWidth) {
        if (w <= 0.0f || h <= 0.0f) {
            return;
        }
        if (borderWidth <= 0.0f) {
            drawRoundedRect(gui, x, y, w, h, radius, fillArgb);
            return;
        }
        drawRoundedRect(gui, x, y, w, h, radius, borderArgb);
        float innerW = w - borderWidth * 2.0f;
        float innerH = h - borderWidth * 2.0f;
        if (innerW > 0.0f && innerH > 0.0f) {
            float innerRadius = Math.max(0.0f, radius - borderWidth);
            drawRoundedRect(gui, x + borderWidth, y + borderWidth, innerW, innerH, innerRadius, fillArgb);
        }
    }

    /**
     * Draws two crisp stacked vector triangles (up above down) — replaces missing Unicode ↕ glyphs.
     */
    public static void drawUpDownArrows(GuiGraphics gui, float cx, float cy, float size, int argb) {
        if (size <= 0.0f) {
            return;
        }
        float triHalfW = size * 0.85f;
        float triH = size * 0.90f;
        float gap = size * 0.35f;

        float a = ((argb >> 24) & 0xFF) / 255.0f;
        float r = ((argb >> 16) & 0xFF) / 255.0f;
        float g = ((argb >> 8) & 0xFF) / 255.0f;
        float b = (argb & 0xFF) / 255.0f;

        gui.flush();
        Matrix4f mat = gui.pose().last().pose();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        try {
            BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
            // Up triangle (▲)
            bb.addVertex(mat, cx, cy - gap - triH, 0).setColor(r, g, b, a);
            bb.addVertex(mat, cx - triHalfW, cy - gap, 0).setColor(r, g, b, a);
            bb.addVertex(mat, cx + triHalfW, cy - gap, 0).setColor(r, g, b, a);
            // Down triangle (▼)
            bb.addVertex(mat, cx, cy + gap + triH, 0).setColor(r, g, b, a);
            bb.addVertex(mat, cx + triHalfW, cy + gap, 0).setColor(r, g, b, a);
            bb.addVertex(mat, cx - triHalfW, cy + gap, 0).setColor(r, g, b, a);
            BufferUploader.drawWithShader(bb.buildOrThrow());
        } finally {
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
        }
    }

    /**
     * Draws a crisp vector left (◀) or right (▶) arrow triangle.
     */
    public static void drawLeftRightArrow(GuiGraphics gui, float cx, float cy, float size, boolean left, int argb) {
        if (size <= 0.0f) {
            return;
        }
        float dir = left ? -1.0f : 1.0f;
        float halfW = size * 0.72f;
        float halfH = size * 0.85f;
        drawTriangle(gui,
                cx + dir * halfW, cy,
                cx - dir * halfW, cy - halfH,
                cx - dir * halfW, cy + halfH,
                argb);
    }

    /**
     * Draws a monochrome GTA-style 8-tooth gear icon with a genuinely transparent circular center cutout.
     */
    public static void drawGearIcon(GuiGraphics gui, float cx, float cy, float radius, int argb) {
        if (radius <= 0.0f) {
            return;
        }
        int toothCount = 8;
        float innerR = radius * 0.34f;
        float bodyOuterR = radius * 0.68f;
        float toothInnerR = bodyOuterR * 0.90f;
        float toothOuterR = radius * 0.94f;
        float baseHalfAngle = (float) (Math.PI / 16.5);
        float tipHalfAngle = (float) (Math.PI / 23.0);

        drawRing(gui, cx, cy, innerR, bodyOuterR, 32, argb);

        float a = ((argb >> 24) & 0xFF) / 255.0f;
        float r = ((argb >> 16) & 0xFF) / 255.0f;
        float g = ((argb >> 8) & 0xFF) / 255.0f;
        float b = (argb & 0xFF) / 255.0f;

        gui.flush();
        Matrix4f mat = gui.pose().last().pose();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        try {
            BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
            for (int i = 0; i < toothCount; i++) {
                float centerAngle = TAU * i / toothCount;
                float aBL = centerAngle - baseHalfAngle;
                float aBR = centerAngle + baseHalfAngle;
                float aTL = centerAngle - tipHalfAngle;
                float aTR = centerAngle + tipHalfAngle;

                float xBL = cx + (float) Math.cos(aBL) * toothInnerR;
                float yBL = cy + (float) Math.sin(aBL) * toothInnerR;
                float xBR = cx + (float) Math.cos(aBR) * toothInnerR;
                float yBR = cy + (float) Math.sin(aBR) * toothInnerR;
                float xTL = cx + (float) Math.cos(aTL) * toothOuterR;
                float yTL = cy + (float) Math.sin(aTL) * toothOuterR;
                float xTR = cx + (float) Math.cos(aTR) * toothOuterR;
                float yTR = cy + (float) Math.sin(aTR) * toothOuterR;

                bb.addVertex(mat, xBL, yBL, 0).setColor(r, g, b, a);
                bb.addVertex(mat, xBR, yBR, 0).setColor(r, g, b, a);
                bb.addVertex(mat, xTR, yTR, 0).setColor(r, g, b, a);

                bb.addVertex(mat, xBL, yBL, 0).setColor(r, g, b, a);
                bb.addVertex(mat, xTR, yTR, 0).setColor(r, g, b, a);
                bb.addVertex(mat, xTL, yTL, 0).setColor(r, g, b, a);
            }
            BufferUploader.drawWithShader(bb.buildOrThrow());
        } finally {
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
        }
    }

    /**
     * Draws a monochrome GTA-style 2x2 rounded-square grid emblem.
     */
    public static void drawGameGridIcon(GuiGraphics gui, float cx, float cy, float radius, int argb) {
        if (radius <= 0.0f) {
            return;
        }
        float outerExtent = radius * 0.78f;
        float gap = radius * 0.22f;
        float cellSize = (outerExtent * 2.0f - gap) * 0.5f;
        float cornerR = cellSize * 0.24f;
        float halfGap = gap * 0.5f;

        float xLeft = cx - halfGap - cellSize;
        float xRight = cx + halfGap;
        float yTop = cy - halfGap - cellSize;
        float yBot = cy + halfGap;

        float a = ((argb >> 24) & 0xFF) / 255.0f;
        float r = ((argb >> 16) & 0xFF) / 255.0f;
        float g = ((argb >> 8) & 0xFF) / 255.0f;
        float b = (argb & 0xFF) / 255.0f;

        gui.flush();
        Matrix4f mat = gui.pose().last().pose();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        try {
            BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
            appendRoundedRectFan(bb, mat, xLeft, yTop, cellSize, cellSize, cornerR, xLeft + cellSize * 0.5f, yTop + cellSize * 0.5f, r, g, b, a);
            appendRoundedRectFan(bb, mat, xRight, yTop, cellSize, cellSize, cornerR, xRight + cellSize * 0.5f, yTop + cellSize * 0.5f, r, g, b, a);
            appendRoundedRectFan(bb, mat, xLeft, yBot, cellSize, cellSize, cornerR, xLeft + cellSize * 0.5f, yBot + cellSize * 0.5f, r, g, b, a);
            appendRoundedRectFan(bb, mat, xRight, yBot, cellSize, cellSize, cornerR, xRight + cellSize * 0.5f, yBot + cellSize * 0.5f, r, g, b, a);
            BufferUploader.drawWithShader(bb.buildOrThrow());
        } finally {
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
        }
    }

    /**
     * Draws a crisp right-pointing play triangle.
     */
    public static void drawPlayIcon(GuiGraphics gui, float cx, float cy, float size, int argb) {
        if (size <= 0.0f) return;
        float halfH = size * 0.52f;
        float leftX = cx - size * 0.34f;
        float rightX = cx + size * 0.48f;
        drawTriangle(gui, leftX, cy - halfH, rightX, cy, leftX, cy + halfH, argb);
    }

    /**
     * Draws a crisp rounded stop square.
     */
    public static void drawStopIcon(GuiGraphics gui, float cx, float cy, float size, int argb) {
        if (size <= 0.0f) return;
        float s = size * 0.72f;
        drawRoundedRect(gui, cx - s * 0.5f, cy - s * 0.5f, s, s, s * 0.16f, argb);
    }

    /**
     * Draws a crisp vector trash can icon (lid handle, lid bar, tapered body, 2 inner ribs).
     */
    public static void drawTrashIcon(GuiGraphics gui, float cx, float cy, float size, int argb) {
        if (size <= 0.0f) return;
        float s = size;
        // Handle on top of lid
        float handleW = s * 0.32f;
        float handleH = s * 0.14f;
        drawRoundedRect(gui, cx - handleW * 0.5f, cy - s * 0.48f, handleW, handleH, handleH * 0.35f, argb);
        // Lid bar
        float lidW = s * 0.80f;
        float lidH = s * 0.13f;
        drawRoundedRect(gui, cx - lidW * 0.5f, cy - s * 0.35f, lidW, lidH, lidH * 0.35f, argb);

        // Tapered bin body + subtle cutout ribs
        float topY = cy - s * 0.18f;
        float botY = cy + s * 0.46f;
        float topHalf = s * 0.33f;
        float botHalf = s * 0.27f;

        float a = ((argb >> 24) & 0xFF) / 255.0f;
        float r = ((argb >> 16) & 0xFF) / 255.0f;
        float g = ((argb >> 8) & 0xFF) / 255.0f;
        float b = (argb & 0xFF) / 255.0f;

        gui.flush();
        Matrix4f mat = gui.pose().last().pose();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        try {
            BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
            // Outer trapezoid frame (left wall, right wall, bottom bar, 2 center ribs)
            float wall = Math.max(0.9f, s * 0.10f);
            // Left wall
            addQuad(bb, mat, cx - topHalf, topY, cx - topHalf + wall, topY, cx - botHalf + wall, botY, cx - botHalf, botY, r, g, b, a);
            // Right wall
            addQuad(bb, mat, cx + topHalf - wall, topY, cx + topHalf, topY, cx + botHalf, botY, cx + botHalf - wall, botY, r, g, b, a);
            // Bottom bar
            addQuad(bb, mat, cx - botHalf, botY - wall, cx + botHalf, botY - wall, cx + botHalf, botY, cx - botHalf, botY, r, g, b, a);
            // 2 inner vertical ribs
            float ribW = Math.max(0.75f, s * 0.08f);
            float ribTop = topY + s * 0.08f;
            float ribBot = botY - wall - s * 0.06f;
            addQuad(bb, mat, cx - s * 0.10f - ribW * 0.5f, ribTop, cx - s * 0.10f + ribW * 0.5f, ribTop,
                    cx - s * 0.08f + ribW * 0.5f, ribBot, cx - s * 0.08f - ribW * 0.5f, ribBot, r, g, b, a);
            addQuad(bb, mat, cx + s * 0.10f - ribW * 0.5f, ribTop, cx + s * 0.10f + ribW * 0.5f, ribTop,
                    cx + s * 0.08f + ribW * 0.5f, ribBot, cx + s * 0.08f - ribW * 0.5f, ribBot, r, g, b, a);
            BufferUploader.drawWithShader(bb.buildOrThrow());
        } finally {
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
        }
    }

    /**
     * Draws 3 animated vertical equalizer bars while a radio preview is playing.
     */
    public static void drawEqualizerIcon(GuiGraphics gui, float cx, float cy, float size, int argb, float timeSec) {
        if (size <= 0.0f) return;
        float barW = Math.max(1.5f, size * 0.22f);
        float gap = size * 0.14f;
        float totalW = barW * 3.0f + gap * 2.0f;
        float startX = cx - totalW * 0.5f;
        float baseY = cy + size * 0.42f;
        float maxH = size * 0.84f;
        float[] phases = {0.0f, 1.9f, 3.5f};
        float[] speeds = {7.2f, 9.4f, 6.1f};

        for (int i = 0; i < 3; i++) {
            float wave = 0.28f + 0.72f * (0.5f + 0.5f * (float) Math.sin(timeSec * speeds[i] + phases[i]));
            float h = Math.max(2.0f, maxH * wave);
            float bx = startX + i * (barW + gap);
            drawRoundedRect(gui, bx, baseY - h, barW, h, barW * 0.4f, argb);
        }
    }

    private static void addQuad(BufferBuilder bb, Matrix4f mat,
                                float x1, float y1, float x2, float y2,
                                float x3, float y3, float x4, float y4,
                                float r, float g, float b, float a) {
        bb.addVertex(mat, x1, y1, 0).setColor(r, g, b, a);
        bb.addVertex(mat, x2, y2, 0).setColor(r, g, b, a);
        bb.addVertex(mat, x3, y3, 0).setColor(r, g, b, a);
        bb.addVertex(mat, x1, y1, 0).setColor(r, g, b, a);
        bb.addVertex(mat, x3, y3, 0).setColor(r, g, b, a);
        bb.addVertex(mat, x4, y4, 0).setColor(r, g, b, a);
    }

    private static void appendRoundedRectFan(BufferBuilder bb, Matrix4f mat,
                                             float x, float y, float w, float h, float rad,
                                             float cx, float cy,
                                             float r, float g, float b, float a) {
        if (rad <= 0.001f) {
            float x2 = x + w;
            float y2 = y + h;
            bb.addVertex(mat, x, y, 0).setColor(r, g, b, a);
            bb.addVertex(mat, x2, y, 0).setColor(r, g, b, a);
            bb.addVertex(mat, x2, y2, 0).setColor(r, g, b, a);
            bb.addVertex(mat, x, y, 0).setColor(r, g, b, a);
            bb.addVertex(mat, x2, y2, 0).setColor(r, g, b, a);
            bb.addVertex(mat, x, y2, 0).setColor(r, g, b, a);
            return;
        }

        // 4 corners * (CORNER_SEGMENTS + 1) perimeter vertices
        int totalPts = 4 * (CORNER_SEGMENTS + 1);
        float[] px = new float[totalPts];
        float[] py = new float[totalPts];
        int idx = 0;

        // Top-right corner: -PI/2 -> 0
        float trCx = x + w - rad;
        float trCy = y + rad;
        for (int i = 0; i <= CORNER_SEGMENTS; i++) {
            float ang = -HALF_PI + HALF_PI * ((float) i / CORNER_SEGMENTS);
            px[idx] = trCx + (float) Math.cos(ang) * rad;
            py[idx] = trCy + (float) Math.sin(ang) * rad;
            idx++;
        }
        // Bottom-right corner: 0 -> PI/2
        float brCx = x + w - rad;
        float brCy = y + h - rad;
        for (int i = 0; i <= CORNER_SEGMENTS; i++) {
            float ang = HALF_PI * ((float) i / CORNER_SEGMENTS);
            px[idx] = brCx + (float) Math.cos(ang) * rad;
            py[idx] = brCy + (float) Math.sin(ang) * rad;
            idx++;
        }
        // Bottom-left corner: PI/2 -> PI
        float blCx = x + rad;
        float blCy = y + h - rad;
        for (int i = 0; i <= CORNER_SEGMENTS; i++) {
            float ang = HALF_PI + HALF_PI * ((float) i / CORNER_SEGMENTS);
            px[idx] = blCx + (float) Math.cos(ang) * rad;
            py[idx] = blCy + (float) Math.sin(ang) * rad;
            idx++;
        }
        // Top-left corner: PI -> 3*PI/2
        float tlCx = x + rad;
        float tlCy = y + rad;
        for (int i = 0; i <= CORNER_SEGMENTS; i++) {
            float ang = (float) Math.PI + HALF_PI * ((float) i / CORNER_SEGMENTS);
            px[idx] = tlCx + (float) Math.cos(ang) * rad;
            py[idx] = tlCy + (float) Math.sin(ang) * rad;
            idx++;
        }

        for (int i = 0; i < totalPts; i++) {
            int next = (i + 1) % totalPts;
            bb.addVertex(mat, cx, cy, 0).setColor(r, g, b, a);
            bb.addVertex(mat, px[i], py[i], 0).setColor(r, g, b, a);
            bb.addVertex(mat, px[next], py[next], 0).setColor(r, g, b, a);
        }
    }
}
