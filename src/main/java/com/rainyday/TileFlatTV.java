package com.rainyday;

import net.minecraft.block.Block;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S35PacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/**
 * Remembers which piece of a joined TV this block is. Saved with the world and sent to players, so a block never has
 * to look at its neighbours while it's being drawn. Does nothing per tick.
 */
public class TileFlatTV extends TileEntity {

    private TVJoin.Part part = TVJoin.Part.SINGLE;

    public TVJoin.Part part() {
        return part;
    }

    void setPart(TVJoin.Part part) {
        this.part = part;
        markDirty();
    }

    @Override
    public boolean canUpdate() {
        return false;
    }

    /** Switching between single and joined changes the block's metadata: keep this through that. */
    @Override
    public boolean shouldRefresh(Block oldBlock, Block newBlock, int oldMeta, int newMeta, World world, int x, int y,
        int z) {
        return oldBlock != newBlock;
    }

    @Override
    public void writeToNBT(NBTTagCompound tag) {
        super.writeToNBT(tag);
        tag.setByte("tvWidth", (byte) part.width);
        tag.setByte("tvHeight", (byte) part.height);
        tag.setByte("tvColumn", (byte) part.column);
        tag.setByte("tvRow", (byte) part.row);
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        int width = tag.getByte("tvWidth"), height = tag.getByte("tvHeight");
        int column = tag.getByte("tvColumn"), row = tag.getByte("tvRow");
        boolean valid = (width == 2 && height == 2 || width == 3 && (height == 2 || height == 3)) && column >= 0
            && column < width
            && row >= 0
            && row < height;
        part = valid ? new TVJoin.Part(width, height, column, row) : TVJoin.Part.SINGLE;
    }

    @Override
    public Packet getDescriptionPacket() {
        NBTTagCompound tag = new NBTTagCompound();
        writeToNBT(tag);
        return new S35PacketUpdateTileEntity(xCoord, yCoord, zCoord, 0, tag);
    }

    @Override
    public void onDataPacket(NetworkManager net, S35PacketUpdateTileEntity packet) {
        readFromNBT(packet.func_148857_g());
        worldObj.markBlockRangeForRenderUpdate(xCoord, yCoord, zCoord, xCoord, yCoord, zCoord);
    }

    /** The picture can be seen from up to 128 blocks away (vanilla's default is 64). Past that the screen is dark. */
    @Override
    @SideOnly(Side.CLIENT)
    public double getMaxRenderDistanceSquared() {
        return 128 * 128;
    }
}
