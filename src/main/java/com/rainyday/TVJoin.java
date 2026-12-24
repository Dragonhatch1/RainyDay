package com.rainyday;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Decides which Flat TV blocks on a wall join into one bigger TV. Only the rules: no world access, just positions
 * on the wall ('across' to the viewer's right, 'up' = height).
 *
 * Biggest first: 3x3, then 2x3 (2 tall, 3 wide), then 2x2. For each size, TVs that already exist are kept before
 * new ones are formed, so a finished TV only changes when it can grow. Blocks left over stay single.
 */
public final class TVJoin {

    /** TV sizes as {width, height} in blocks, biggest first. */
    private static final int[][] SIZES = { { 3, 3 }, { 3, 2 }, { 2, 2 } };

    private TVJoin() {}

    /** Which piece of which size of TV a block is. Column 0 = left, row 0 = top, as the viewer sees it. */
    public static final class Part {

        public static final Part SINGLE = new Part(1, 1, 0, 0);

        public final int width, height, column, row;

        public Part(int width, int height, int column, int row) {
            this.width = width;
            this.height = height;
            this.column = column;
            this.row = row;
        }

        public boolean joined() {
            return width > 1;
        }

        @Override
        public boolean equals(Object o) {
            if (!(o instanceof Part)) return false;
            Part p = (Part) o;
            return p.width == width && p.height == height && p.column == column && p.row == row;
        }

        @Override
        public int hashCode() {
            return ((width * 31 + height) * 31 + column) * 31 + row;
        }
    }

    /** A block's position on the wall. */
    public static final class Cell implements Comparable<Cell> {

        public final int across, up;

        public Cell(int across, int up) {
            this.across = across;
            this.up = up;
        }

        /** Bottom row first, then left to right. */
        @Override
        public int compareTo(Cell c) {
            return up != c.up ? Integer.compare(up, c.up) : Integer.compare(across, c.across);
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Cell && ((Cell) o).across == across && ((Cell) o).up == up;
        }

        @Override
        public int hashCode() {
            return across * 31 + up;
        }
    }

    /**
     * @param now every connected block and the piece it is at the moment
     * @return the piece each of those blocks should be
     */
    public static Map<Cell, Part> join(Map<Cell, Part> now) {
        List<Cell> cells = new ArrayList<>(now.keySet());
        cells.sort(null);
        Map<Cell, Part> result = new HashMap<>();
        for (int[] size : SIZES) {
            for (Cell corner : cells) claim(corner, size[0], size[1], now, true, result);
            for (Cell corner : cells) claim(corner, size[0], size[1], now, false, result);
        }
        for (Cell cell : cells) result.putIfAbsent(cell, Part.SINGLE);
        return result;
    }

    /** Makes a TV with this bottom left corner if all its blocks are there and free (and already are that TV). */
    private static void claim(Cell corner, int width, int height, Map<Cell, Part> now, boolean existingOnly,
        Map<Cell, Part> result) {
        Map<Cell, Part> tv = new HashMap<>();
        for (int column = 0; column < width; column++) {
            for (int row = 0; row < height; row++) {
                Cell cell = new Cell(corner.across + column, corner.up + height - 1 - row);
                Part part = new Part(width, height, column, row), old = now.get(cell);
                if (old == null || result.containsKey(cell) || existingOnly && !old.equals(part)) return;
                tv.put(cell, part);
            }
        }
        result.putAll(tv);
    }
}
