package com.rainyday;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

import net.minecraft.block.Block;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.Facing;
import net.minecraft.util.IIcon;
import net.minecraft.util.MathHelper;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/**
 * Flat TV: a thin, wall-hung Weather TV that grows. One block is a dark screen; put together in a 2x2, 2x3 (2 tall,
 * 3 wide) or 3x3 on the same wall, they turn into one TV of that size, with a weather presenter showing the
 * current weather, then what's up next. Right-click any part for the forecast in chat, like the Weather TV.
 *
 * Joining: whenever a block is placed or broken, the server finds the connected blocks of the same kind that face
 * the same way and lets TVJoin decide which TVs they make. Each block's piece is kept in its TileFlatTV.
 *
 * Metadata: the side the screen is on (2-5, like the Weather TV), plus 8 while it's part of a joined TV, which is
 * when it gives off light. FlatTVRenderer draws it.
 */
public class BlockFlatTV extends BlockContainer {

    /** How far the TV sticks out from the wall: 6 of a block's 16 pixels. */
    public static final float DEPTH = 6 / 16F;

    private static final int JOINED = 8;

    /** Set by ClientProxy; stays 0 on a server, where nothing is drawn. */
    static int renderId;

    /** "black" or "silver": picks the textures. */
    public final String style;

    public BlockFlatTV(String style) {
        super(Material.iron);
        this.style = style;
        setBlockName("rainyday.flat_tv_" + style);
        setBlockTextureName(RainyDay.MODID + ":flat_tv_" + style);
        setHardness(2.0F);
        setResistance(10.0F);
        setStepSound(soundTypeMetal);
        setCreativeTab(CreativeTabs.tabDecorations);
    }

    @Override
    public TileEntity createNewTileEntity(World world, int meta) {
        return new TileFlatTV();
    }

    /** The side the screen is on, 2-5. */
    static int facing(int meta) {
        int side = meta & 7;
        return side < 2 || side > 5 ? 3 : side;
    }

    /** Which piece of a TV the block here is; a single one if that isn't known. */
    static TVJoin.Part partAt(IBlockAccess world, int x, int y, int z) {
        TileEntity tile = world.getTileEntity(x, y, z);
        return tile instanceof TileFlatTV ? ((TileFlatTV) tile).part() : TVJoin.Part.SINGLE;
    }

    /** The viewer's right, looking at a screen on this side. */
    static int rightX(int facing) {
        return facing == 3 ? 1 : facing == 2 ? -1 : 0;
    }

    static int rightZ(int facing) {
        return facing == 4 ? 1 : facing == 5 ? -1 : 0;
    }

    // ---- Placing and using ----

    @Override
    public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player, int hitSide, float hitX,
        float hitY, float hitZ) {
        // Building a bigger TV: clicking the edge of one with another in hand places it instead.
        ItemStack held = player.getHeldItem();
        if (held != null && Block.getBlockFromItem(held.getItem()) instanceof BlockFlatTV
            && hitSide != facing(world.getBlockMetadata(x, y, z))) return false;
        if (!world.isRemote) Forecast.sendTo(player, world);
        return true;
    }

    /** Hangs on the wall that was clicked, or lines up with the Flat TV whose edge was clicked. */
    @Override
    public int onBlockPlaced(World world, int x, int y, int z, int side, float hitX, float hitY, float hitZ, int meta) {
        int cx = x - Facing.offsetsXForSide[side], cy = y - Facing.offsetsYForSide[side],
            cz = z - Facing.offsetsZForSide[side];
        if (world.getBlock(cx, cy, cz) instanceof BlockFlatTV) {
            int facing = facing(world.getBlockMetadata(cx, cy, cz));
            if (side != facing && side != Facing.oppositeSide[facing]) return facing;
        }
        return side >= 2 ? side : 0; // 0 = clicked a floor or ceiling: onBlockPlacedBy turns it to the player
    }

    @Override
    public void onBlockAdded(World world, int x, int y, int z) {
        super.onBlockAdded(world, x, y, z);
        if (world.getBlockMetadata(x, y, z) != 0) rejoin(world, x, y, z, world.getBlockMetadata(x, y, z));
    }

    @Override
    public void onBlockPlacedBy(World world, int x, int y, int z, EntityLivingBase placer, ItemStack stack) {
        if (world.getBlockMetadata(x, y, z) != 0) return;
        int[] screenSide = { 2, 5, 3, 4 }; // player facing south, west, north, east -> screen north, east, south, west
        int facing = screenSide[MathHelper.floor_double(placer.rotationYaw * 4.0F / 360.0F + 0.5D) & 3];
        world.setBlockMetadataWithNotify(x, y, z, facing, 2);
        if (!world.isRemote) rejoin(world, x, y, z, facing);
    }

    @Override
    public void breakBlock(World world, int x, int y, int z, Block block, int meta) {
        super.breakBlock(world, x, y, z, block, meta); // removes the TileFlatTV
        int rx = rightX(facing(meta)), rz = rightZ(facing(meta));
        rejoin(world, x + rx, y, z + rz, meta);
        rejoin(world, x - rx, y, z - rz, meta);
        rejoin(world, x, y + 1, z, meta);
        rejoin(world, x, y - 1, z, meta);
    }

    // ---- Joining (server side) ----

    /** Works out again which TVs the blocks connected to this one make. Does nothing if this isn't a matching TV. */
    private void rejoin(World world, int x, int y, int z, int meta) {
        int facing = facing(meta), rx = rightX(facing), rz = rightZ(facing);

        Map<TVJoin.Cell, TVJoin.Part> now = new HashMap<>();
        Deque<TVJoin.Cell> todo = new ArrayDeque<>();
        todo.add(new TVJoin.Cell(0, 0));
        while (!todo.isEmpty()) {
            TVJoin.Cell cell = todo.remove();
            int cx = x + cell.across * rx, cy = y + cell.up, cz = z + cell.across * rz;
            if (now.containsKey(cell) || world.getBlock(cx, cy, cz) != this
                || facing(world.getBlockMetadata(cx, cy, cz)) != facing) continue;
            TVJoin.Part part = partAt(world, cx, cy, cz);
            now.put(cell, part);
            // The rest of its TV, even across an unloaded chunk's edge, so no TV is left with a piece missing...
            for (int column = 0; column < part.width; column++) {
                for (int row = 0; row < part.height; row++)
                    todo.add(new TVJoin.Cell(cell.across + column - part.column, cell.up + part.row - row));
            }
            // ...and its neighbours, where loaded.
            for (int[] step : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
                TVJoin.Cell next = new TVJoin.Cell(cell.across + step[0], cell.up + step[1]);
                if (world.blockExists(x + next.across * rx, y + next.up, z + next.across * rz)) todo.add(next);
            }
        }

        for (Map.Entry<TVJoin.Cell, TVJoin.Part> entry : TVJoin.join(now)
            .entrySet()) {
            TVJoin.Cell cell = entry.getKey();
            TVJoin.Part part = entry.getValue();
            if (part.equals(now.get(cell))) continue;
            int cx = x + cell.across * rx, cy = y + cell.up, cz = z + cell.across * rz;
            TileEntity tile = world.getTileEntity(cx, cy, cz);
            if (!(tile instanceof TileFlatTV)) continue;
            ((TileFlatTV) tile).setPart(part);
            world.setBlockMetadataWithNotify(cx, cy, cz, facing | (part.joined() ? JOINED : 0), 2);
            world.markBlockForUpdate(cx, cy, cz); // sends the piece to players
            world.func_147451_t(cx, cy, cz); // the light it gives off may have changed
        }
    }

    // ---- Shape and light ----

    /** Same dim glow as the Weather TV, but only once it's a working TV. */
    @Override
    public int getLightValue(IBlockAccess world, int x, int y, int z) {
        return world.getBlock(x, y, z) == this && (world.getBlockMetadata(x, y, z) & JOINED) != 0 ? 7 : 0;
    }

    @Override
    public boolean isOpaqueCube() {
        return false;
    }

    @Override
    public boolean renderAsNormalBlock() {
        return false;
    }

    @Override
    public int getRenderType() {
        return renderId;
    }

    @Override
    public void setBlockBoundsBasedOnState(IBlockAccess world, int x, int y, int z) {
        int facing = facing(world.getBlockMetadata(x, y, z));
        setBlockBounds(
            facing == 4 ? 1 - DEPTH : 0,
            0,
            facing == 2 ? 1 - DEPTH : 0,
            facing == 5 ? DEPTH : 1,
            1,
            facing == 3 ? DEPTH : 1);
    }

    @Override
    public AxisAlignedBB getCollisionBoundingBoxFromPool(World world, int x, int y, int z) {
        setBlockBoundsBasedOnState(world, x, y, z);
        return super.getCollisionBoundingBoxFromPool(world, x, y, z);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public AxisAlignedBB getSelectedBoundingBoxFromPool(World world, int x, int y, int z) {
        setBlockBoundsBasedOnState(world, x, y, z);
        return super.getSelectedBoundingBoxFromPool(world, x, y, z);
    }

    /** One sheet with every side of every size on it; FlatTVRenderer picks the right bit. */
    @Override
    @SideOnly(Side.CLIENT)
    public void registerBlockIcons(IIconRegister reg) {
        blockIcon = reg.registerIcon(getTextureName());
    }

    @Override
    @SideOnly(Side.CLIENT)
    public IIcon getIcon(int side, int meta) {
        return blockIcon;
    }
}
