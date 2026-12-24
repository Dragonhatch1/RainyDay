package com.rainyday;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.block.Block;
import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.Facing;
import net.minecraft.util.IIcon;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.IBlockAccess;

import org.lwjgl.opengl.GL11;

import cpw.mods.fml.client.registry.ISimpleBlockRenderingHandler;

/**
 * Draws the Flat TVs, in two parts:
 * - Body: the thin box with a switched-off screen, drawn with the rest of the chunk. Each block takes its own bit
 * of the 256x256 sheet textures/blocks/flat_tv_(style).png, and sides between joined blocks are left out.
 * - Picture: the front of a joined TV, drawn just over the switched-off screen every frame from a texture of its
 * own (textures/tv/). So changing pictures doesn't redraw any chunks, and pictures that aren't on cost nothing.
 *
 * The textures are made by docs/mockups/large-tv/export.js.
 */
public final class FlatTVRenderer {

    /** Pixels per block in the textures, and the size of the body sheet. */
    private static final int BLOCK = 32, SHEET = 256;
    private static final float DEPTH = BlockFlatTV.DEPTH;
    /** DEPTH in texture pixels. */
    private static final int THICK = 12;

    private FlatTVRenderer() {}

    // Where each size's parts start on the sheet. Keep in step with SHEET in export.js.

    private static int frontX(int width) {
        return width == 3 ? 0 : 192;
    }

    private static int frontY(int width, int height) {
        return width == 3 ? (height == 3 ? 0 : 96) : width == 2 ? 0 : 128;
    }

    private static int backX(int width) {
        return width == 3 ? 96 : width == 2 ? 192 : 224;
    }

    private static int backY(int width, int height) {
        return width == 2 ? 64 : frontY(width, height);
    }

    /** Top and bottom edge: 12 pixels tall, at y 160. */
    private static int topX(int width) {
        return width == 3 ? 0 : width == 2 ? 96 : 160;
    }

    /** Left and right edge: 12 pixels wide, starting at y 160. */
    private static int sideX(int height) {
        return height == 3 ? 240 : height == 2 ? 224 : 208;
    }

    private static final int EDGES_Y = 160;

    /**
     * Turns positions on the TV into positions in the world: 'across' to the viewer's right, 'up', and 'out' from
     * the wall toward the viewer, each 0 to 1 within the block.
     */
    private static final class Pen {

        final Tessellator t = Tessellator.instance;
        final double x, y, z;
        final int rx, rz, fx, fz;

        Pen(double x, double y, double z, int facing) {
            this.x = x;
            this.y = y;
            this.z = z;
            rx = BlockFlatTV.rightX(facing);
            rz = BlockFlatTV.rightZ(facing);
            fx = Facing.offsetsXForSide[facing];
            fz = Facing.offsetsZForSide[facing];
        }

        void point(double across, double up, double out, double u, double v) {
            double a = across - .5, o = out - .5;
            t.addVertexWithUV(x + .5 + a * rx + o * fx, y + up, z + .5 + a * rz + o * fz, u, v);
        }

        /** The screen side, 'out' from the wall. */
        void front(double out, double u0, double v0, double u1, double v1) {
            point(0, 1, out, u0, v0);
            point(0, 0, out, u0, v1);
            point(1, 0, out, u1, v1);
            point(1, 1, out, u1, v0);
        }
    }

    /** The body. Keeps nothing between calls. */
    public static class Body implements ISimpleBlockRenderingHandler {

        private final int id;

        public Body(int id) {
            this.id = id;
        }

        @Override
        public int getRenderId() {
            return id;
        }

        @Override
        public boolean shouldRender3DInInventory(int modelId) {
            return true;
        }

        /** In the hand and in inventories: a single TV, screen toward you like the Weather TV. */
        @Override
        public void renderInventoryBlock(Block block, int metadata, int modelId, RenderBlocks renderer) {
            Pen pen = new Pen(-.5, -.5, -.5 + (1 - DEPTH) / 2, 3);
            GL11.glColor4f(1, 1, 1, 1);
            for (int side = 0; side < 6; side++) {
                pen.t.startDrawingQuads();
                pen.t.setNormal(
                    Facing.offsetsXForSide[side],
                    Facing.offsetsYForSide[side],
                    Facing.offsetsZForSide[side]);
                face(pen, side, 3, TVJoin.Part.SINGLE, block.getIcon(side, 0), false);
                pen.t.draw();
            }
        }

        @Override
        public boolean renderWorldBlock(IBlockAccess world, int x, int y, int z, Block block, int modelId,
            RenderBlocks renderer) {
            int facing = BlockFlatTV.facing(world.getBlockMetadata(x, y, z));
            TVJoin.Part part = BlockFlatTV.partAt(world, x, y, z);
            boolean cracks = renderer.hasOverrideBlockTexture(); // being broken: the crack texture over every side
            IIcon icon = cracks ? renderer.overrideBlockTexture : block.getIcon(0, 0);
            Pen pen = new Pen(x, y, z, facing);
            boolean drawn = false;
            for (int side = 0; side < 6; side++) {
                int nx = x + Facing.offsetsXForSide[side], ny = y + Facing.offsetsYForSide[side],
                    nz = z + Facing.offsetsZForSide[side];
                boolean front = side == facing; // set back from the block's edge, so nothing beside it can hide it
                if (!front && (insideTV(pen, side, facing, part) || world.getBlock(nx, ny, nz)
                    .isOpaqueCube())) continue;
                pen.t.setBrightness(
                    front ? block.getMixedBrightnessForBlock(world, x, y, z)
                        : block.getMixedBrightnessForBlock(world, nx, ny, nz));
                float shade = shade(side);
                pen.t.setColorOpaque_F(shade, shade, shade);
                face(pen, side, facing, part, icon, cracks);
                drawn = true;
            }
            return drawn;
        }

        /** Is this side against another piece of the same TV? */
        private static boolean insideTV(Pen pen, int side, int facing, TVJoin.Part part) {
            if (side == 0) return part.row < part.height - 1;
            if (side == 1) return part.row > 0;
            if (side == Facing.oppositeSide[facing]) return false;
            return isRight(pen, side) ? part.column < part.width - 1 : part.column > 0;
        }

        private static boolean isRight(Pen pen, int side) {
            return Facing.offsetsXForSide[side] == pen.rx && Facing.offsetsZForSide[side] == pen.rz;
        }

        private static void face(Pen pen, int side, int facing, TVJoin.Part part, IIcon icon, boolean cracks) {
            int w = part.width, h = part.height, column = part.column, row = part.row;
            if (side == facing) {
                Area a = new Area(icon, cracks, frontX(w) + column * BLOCK, frontY(w, h) + row * BLOCK, BLOCK, BLOCK);
                pen.front(DEPTH, a.u0, a.v0, a.u1, a.v1);
            } else if (side == Facing.oppositeSide[facing]) { // seen from behind, so left and right swap
                Area a = new Area(
                    icon,
                    cracks,
                    backX(w) + (w - 1 - column) * BLOCK,
                    backY(w, h) + row * BLOCK,
                    BLOCK,
                    BLOCK);
                pen.point(1, 1, 0, a.u0, a.v0);
                pen.point(1, 0, 0, a.u0, a.v1);
                pen.point(0, 0, 0, a.u1, a.v1);
                pen.point(0, 1, 0, a.u1, a.v0);
            } else if (side < 2) { // on the sheet: wall side at the top, screen side at the bottom
                Area a = new Area(icon, cracks, topX(w) + column * BLOCK, EDGES_Y, BLOCK, THICK);
                if (side == 1) {
                    pen.point(0, 1, 0, a.u0, a.v0);
                    pen.point(0, 1, DEPTH, a.u0, a.v1);
                    pen.point(1, 1, DEPTH, a.u1, a.v1);
                    pen.point(1, 1, 0, a.u1, a.v0);
                } else {
                    pen.point(0, 0, DEPTH, a.u0, a.v1);
                    pen.point(0, 0, 0, a.u0, a.v0);
                    pen.point(1, 0, 0, a.u1, a.v0);
                    pen.point(1, 0, DEPTH, a.u1, a.v1);
                }
            } else { // on the sheet: screen side at the left, wall side at the right
                Area a = new Area(icon, cracks, sideX(h), EDGES_Y + row * BLOCK, THICK, BLOCK);
                if (isRight(pen, side)) {
                    pen.point(1, 1, DEPTH, a.u0, a.v0);
                    pen.point(1, 0, DEPTH, a.u0, a.v1);
                    pen.point(1, 0, 0, a.u1, a.v1);
                    pen.point(1, 1, 0, a.u1, a.v0);
                } else {
                    pen.point(0, 1, 0, a.u1, a.v0);
                    pen.point(0, 0, 0, a.u1, a.v1);
                    pen.point(0, 0, DEPTH, a.u0, a.v1);
                    pen.point(0, 1, DEPTH, a.u0, a.v0);
                }
            }
        }
    }

    /** A rectangle of the sheet as texture coordinates; for cracks, the same amount of the crack texture. */
    private static final class Area {

        final double u0, v0, u1, v1;

        Area(IIcon icon, boolean cracks, int x, int y, int width, int height) {
            double unit = cracks ? 16D / BLOCK : 16D / SHEET;
            int left = cracks ? 0 : x, top = cracks ? 0 : y;
            u0 = icon.getInterpolatedU(left * unit);
            v0 = icon.getInterpolatedV(top * unit);
            u1 = icon.getInterpolatedU((left + width) * unit);
            v1 = icon.getInterpolatedV((top + height) * unit);
        }
    }

    /** How bright vanilla draws each side of a block: top, bottom, north/south, west/east. */
    private static float shade(int side) {
        return side == 1 ? 1F : side == 0 ? .5F : side < 4 ? .8F : .6F;
    }

    /** The picture on joined TVs. */
    public static class Picture extends TileEntitySpecialRenderer {

        private static final int FRAMES = 24;
        /** 2 ticks a frame: the whole loop takes 2.4 seconds. */
        private static final int TICKS_PER_FRAME = 2;
        /** In front of the switched-off screen, so the two don't flicker. */
        private static final double GAP = .004;

        private final Map<String, ResourceLocation> textures = new HashMap<>();

        @Override
        public void renderTileEntityAt(TileEntity tile, double x, double y, double z, float partialTicks) {
            if (!(tile instanceof TileFlatTV) || !(tile.getBlockType() instanceof BlockFlatTV)) return;
            TVJoin.Part part = ((TileFlatTV) tile).part();
            if (!part.joined()) return;

            String name = ((BlockFlatTV) tile.getBlockType()).style + "_"
                + part.height
                + "x"
                + part.width
                + "_"
                + TVScreens.flatShowing();
            ResourceLocation texture = textures.get(name);
            if (texture == null) {
                texture = new ResourceLocation(RainyDay.MODID, "textures/tv/" + name + ".png");
                textures.put(name, texture);
            }
            bindTexture(texture);

            int facing = BlockFlatTV.facing(tile.getBlockMetadata());
            long frame = tile.getWorldObj()
                .getTotalWorldTime() / TICKS_PER_FRAME
                % FRAMES;
            double u = 1D / part.width, v = 1D / (part.height * FRAMES);
            double left = part.column * u, top = (frame * part.height + part.row) * v;

            // Lit like the block it's on: the game has already set the light for this position.
            float shade = shade(facing);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glEnable(GL11.GL_POLYGON_OFFSET_FILL); // keeps it in front from far away too
            GL11.glPolygonOffset(-1F, -10F);
            Pen pen = new Pen(x, y, z, facing);
            pen.t.startDrawingQuads();
            pen.t.setColorOpaque_F(shade, shade, shade);
            pen.t.setNormal(Facing.offsetsXForSide[facing], 0, Facing.offsetsZForSide[facing]);
            pen.front(DEPTH + GAP, left, top, left + u, top + v);
            pen.t.draw();
            GL11.glPolygonOffset(0F, 0F);
            GL11.glDisable(GL11.GL_POLYGON_OFFSET_FILL);
            GL11.glEnable(GL11.GL_LIGHTING);
            GL11.glColor4f(1, 1, 1, 1);
        }
    }
}
