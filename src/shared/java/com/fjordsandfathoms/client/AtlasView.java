package com.fjordsandfathoms.client;

import com.fjordsandfathoms.atlas.Chart;
import com.fjordsandfathoms.terrain.Island;
import com.fjordsandfathoms.terrain.Landmark;
import com.fjordsandfathoms.terrain.LandmarkKind;
import com.fjordsandfathoms.terrain.Skerries;
import com.fjordsandfathoms.terrain.Terrain;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

/** What the atlas shows and how it is moved around. The screens for the different versions of the game only pass things on. */
final class AtlasView {
    private static final int INK = 0xFF3B2719;
    private static final int FADED_INK = 0xFF7A5F43;
    private static final int LIGHT_INK = 0x18513A26;
    private static final int LABEL = 0xFFEAD9B4;
    /** Width of the frame around the map, and the size of its corners in the texture. */
    private static final int FRAME = 12;
    private static final int CORNER = 32;
    private static final int ICON = 16;
    private static final int[][] SIDES = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};
    /** Screen pixels for each pixel of a drawn region. */
    private static final double[] ZOOMS = {0.25, 0.5, 1, 2, 4};
    private static final double PAN = 24;

    /** Stays as it was when the atlas is opened again. */
    private static int zoom = 3;

    private final AtlasTiles tiles = new AtlasTiles();
    private int left;
    private int top;
    private int right;
    private int bottom;
    /** Block in the middle of the map. */
    private double centerX;
    private double centerZ;
    private boolean following = true;

    void resize(int width, int height) {
        int marginX = Math.max(8, width / 16);
        int marginY = Math.max(6, height / 16);
        left = marginX + FRAME;
        top = marginY + FRAME;
        right = width - marginX - FRAME;
        bottom = height - marginY - FRAME - 12;
    }

    void close() {
        tiles.close();
    }

    // --- moving around

    void drag(double byX, double byY) {
        following = false;
        centerX -= byX / scale();
        centerZ -= byY / scale();
    }

    /** Zooms so that the place under the mouse stays where it is. */
    void zoom(double mouseX, double mouseY, double by) {
        double blockX = blockX(mouseX);
        double blockZ = blockZ(mouseY);
        int before = zoom;
        zoom = Math.max(0, Math.min(ZOOMS.length - 1, zoom + (by > 0 ? 1 : by < 0 ? -1 : 0)));
        if (zoom != before && !following) {
            centerX = blockX - (mouseX - middleX()) / scale();
            centerZ = blockZ - (mouseY - middleY()) / scale();
        }
    }

    /** @param key one of the numbers in InputConstants, which are not the same in every version of the game */
    boolean key(int key) {
        switch (key) {
            case InputConstants.KEY_RIGHT, InputConstants.KEY_D -> drag(-PAN, 0);
            case InputConstants.KEY_LEFT, InputConstants.KEY_A -> drag(PAN, 0);
            case InputConstants.KEY_DOWN, InputConstants.KEY_S -> drag(0, -PAN);
            case InputConstants.KEY_UP, InputConstants.KEY_W -> drag(0, PAN);
            case InputConstants.KEY_EQUALS, InputConstants.KEY_ADD -> zoom(middleX(), middleY(), 1);
            case InputConstants.KEY_MINUS -> zoom(middleX(), middleY(), -1);
            case InputConstants.KEY_SPACE -> following = true;
            default -> {
                return false;
            }
        }
        return true;
    }

    private static double scale() {
        return ZOOMS[zoom] / MapPainter.SCALE;
    }

    private double middleX() {
        return (left + right) / 2.0;
    }

    private double middleY() {
        return (top + bottom) / 2.0;
    }

    private double blockX(double x) {
        return centerX + (x - middleX()) / scale();
    }

    private double blockZ(double y) {
        return centerZ + (y - middleY()) / scale();
    }

    private int screenX(double block) {
        return (int) Math.round(middleX() + (block - centerX) * scale());
    }

    private int screenY(double block) {
        return (int) Math.round(middleY() + (block - centerZ) * scale());
    }

    // --- drawing

    void draw(Brush brush, int mouseX, int mouseY) {
        LocalPlayer player = Minecraft.getInstance().player;
        Terrain terrain = KnownWorld.terrain();
        if (player == null || terrain == null) {
            return;
        }
        if (following) {
            centerX = player.getX();
            centerZ = player.getZ();
        }
        frame(brush);
        brush.clip(left, top, right, bottom);
        parchment(brush);
        grid(brush);
        map(brush);
        names(brush, terrain);
        List<Long> hovered = marks(brush, mouseX, mouseY);
        brush.image(Brush.ICONS, screenX(player.getX()) - ICON / 2, screenY(player.getZ()) - ICON / 2, ICON, ICON,
                Math.floorMod(Math.round(player.getYRot() / 22.5F) + 8, 16) % 8 * ICON,
                2 * ICON + Math.floorMod(Math.round(player.getYRot() / 22.5F) + 8, 16) / 8 * ICON, ICON, ICON, 128, 128);
        brush.image(Brush.ICONS, right - 38, top + 6, 32, 32, 0, 64, 32, 32, 128, 128);
        brush.endClip();
        brush.fill(left, bottom, right, bottom + 1, FADED_INK);
        footer(brush, mouseX, mouseY);
        if (!hovered.isEmpty()) {
            label(brush, terrain, hovered, mouseX, mouseY);
        }
    }

    /** A border with fixed corners and repeated sides. */
    private void frame(Brush brush) {
        int x0 = left - FRAME;
        int y0 = top - FRAME;
        int x1 = right + FRAME;
        int y1 = bottom + FRAME + 12;
        for (int y = y0; y < y1; ) {
            boolean first = y == y0;
            boolean last = y1 - y <= CORNER;
            int height = first ? CORNER : last ? y1 - y : Math.min(CORNER, y1 - CORNER - y);
            if (height <= 0) {
                height = y1 - y;
                last = true;
            }
            int v = first ? 0 : last ? 3 * CORNER - height : CORNER;
            for (int x = x0; x < x1; ) {
                boolean start = x == x0;
                boolean end = x1 - x <= CORNER;
                int width = start ? CORNER : end ? x1 - x : Math.min(CORNER, x1 - CORNER - x);
                if (width <= 0) {
                    width = x1 - x;
                    end = true;
                }
                int u = start ? 0 : end ? 3 * CORNER - width : CORNER;
                brush.image(Brush.FRAME, x, y, width, height, u, v, width, height, 128, 128);
                x += width;
            }
            y += height;
        }
    }

    private void parchment(Brush brush) {
        // Moves along with the map, so that it feels like one large sheet.
        int startX = left - Math.floorMod(left - screenX(0), 128);
        int startY = top - Math.floorMod(top - screenY(0), 128);
        for (int y = startY; y < bottom; y += 128) {
            for (int x = startX; x < right; x += 128) {
                brush.image(Brush.PARCHMENT, x, y, 128, 128, 0, 0, 128, 128, 128, 128);
            }
        }
    }

    private void grid(Brush brush) {
        int step = Chart.REGION * 16 * (zoom == 0 ? 2 : 1);
        for (int x = Math.floorDiv((int) blockX(left), step) * step; screenX(x) < right; x += step) {
            brush.fill(screenX(x), top, screenX(x) + 1, bottom, LIGHT_INK);
        }
        for (int z = Math.floorDiv((int) blockZ(top), step) * step; screenY(z) < bottom; z += step) {
            brush.fill(left, screenY(z), right, screenY(z) + 1, LIGHT_INK);
        }
    }

    private void map(Brush brush) {
        int region = Chart.REGION * 16;
        int size = (int) Math.round(region * scale());
        int lastX = Math.floorDiv((int) blockX(right), region);
        int lastZ = Math.floorDiv((int) blockZ(bottom), region);
        for (int x = Math.floorDiv((int) blockX(left), region); x <= lastX; x++) {
            for (int z = Math.floorDiv((int) blockZ(top), region); z <= lastZ; z++) {
                TileTexture tile = tiles.get(x, z);
                if (tile != null) {
                    brush.tile(tile, screenX((double) x * region), screenY((double) z * region), size);
                }
            }
        }
    }

    private void names(Brush brush, Terrain terrain) {
        if (zoom == 0) {
            return;
        }
        Chart chart = KnownWorld.chart();
        int lastX = Skerries.cell(blockX(right));
        int lastZ = Skerries.cell(blockZ(bottom));
        for (int x = Skerries.cell(blockX(left)); x <= lastX; x++) {
            for (int z = Skerries.cell(blockZ(top)); z <= lastZ; z++) {
                Island island = terrain.land().island(x, z);
                if (island != null && chart.isSeen((int) Math.floor(island.x()) >> 4, (int) Math.floor(island.z()) >> 4)) {
                    Component name = Component.literal(island.name());
                    int width = brush.width(name);
                    // Below the island, where it does not cover the peaks.
                    double below = Math.abs(island.sin()) * island.length() + Math.abs(island.cos()) * island.width();
                    int left = screenX(island.x()) - width / 2;
                    int top = clearOfMarks(left, screenY(island.z() + Math.min(below, 200) * 0.8) + 4, width);
                    // A light rim, because mountains are as dark as the ink.
                    for (int[] side : SIDES) {
                        brush.text(name, left + side[0], top + side[1], LABEL);
                    }
                    brush.text(name, left, top, INK);
                }
            }
        }
    }

    /** @return the height for a name that is nearest to where it should be and has no icons on it */
    private int clearOfMarks(int x, int y, int width) {
        for (int step = 0; step < 12; step++) {
            // Down, up, further down, further up...
            int tried = y + (step % 2 == 0 ? step / 2 : -(step + 1) / 2) * 6;
            boolean clear = true;
            for (long id : KnownWorld.chart().marks().keySet()) {
                int markX = screenX(Landmark.x(id) + 0.5);
                int markY = screenY(Landmark.z(id) + 0.5);
                clear &= markX + ICON / 2 < x || markX - ICON / 2 > x + width || markY + ICON / 2 < tried || markY - ICON / 2 > tried + 8;
            }
            if (clear) {
                return tried;
            }
        }
        return y;
    }

    /** @return the marks under the mouse */
    private List<Long> marks(Brush brush, int mouseX, int mouseY) {
        List<Long> hovered = new ArrayList<>();
        for (Map.Entry<Long, Integer> mark : KnownWorld.chart().marks().entrySet()) {
            long id = mark.getKey();
            int x = screenX(Landmark.x(id) + 0.5) - ICON / 2;
            int y = screenY(Landmark.z(id) + 0.5) - ICON / 2;
            if (x > right || y > bottom || x + ICON < left || y + ICON < top) {
                continue;
            }
            brush.image(Brush.ICONS, x, y, ICON, ICON, Landmark.kind(id).ordinal() * ICON, mark.getValue() == Chart.EXPLORED ? 0 : ICON,
                    ICON, ICON, 128, 128);
            if (mouseX >= x && mouseX < x + ICON && mouseY >= y && mouseY < y + ICON && isInside(mouseX, mouseY)) {
                hovered.add(id);
            }
        }
        return hovered;
    }

    private boolean isInside(int x, int y) {
        return x >= left && x < right && y >= top && y < bottom;
    }

    private void footer(Brush brush, int mouseX, int mouseY) {
        int explored = 0;
        int sighted = 0;
        for (int state : KnownWorld.chart().marks().values()) {
            if (state == Chart.EXPLORED) {
                explored++;
            } else {
                sighted++;
            }
        }
        int y = bottom + 3;
        brush.text(Component.translatable("atlas.fjords_and_fathoms.found", explored, sighted), left + 2, y, INK);
        Component place = isInside(mouseX, mouseY)
                ? Component.literal((int) Math.floor(blockX(mouseX)) + ", " + (int) Math.floor(blockZ(mouseY)))
                : Component.translatable("atlas.fjords_and_fathoms.help");
        brush.text(place, right - 2 - brush.width(place), y, FADED_INK);
    }

    private void label(Brush brush, Terrain terrain, List<Long> hovered, int mouseX, int mouseY) {
        List<Component> lines = new ArrayList<>();
        int width = 0;
        for (long id : hovered.subList(0, Math.min(5, hovered.size()))) {
            LandmarkKind kind = Landmark.kind(id);
            String state = KnownWorld.chart().mark(id) == Chart.EXPLORED ? "" : ".unexplored";
            lines.add(Component.translatable("landmark.fjords_and_fathoms." + kind.key() + state));
        }
        long first = hovered.get(0);
        Island island = nearestIsland(terrain, Landmark.x(first), Landmark.z(first));
        String place = Landmark.x(first) + ", " + Landmark.z(first);
        lines.add(Component.literal(island == null || Landmark.kind(first) == LandmarkKind.FOG_BANK ? place : island.name() + " (" + place + ")"));
        for (Component line : lines) {
            width = Math.max(width, brush.width(line));
        }
        int height = lines.size() * 11 + 5;
        int x = mouseX + 10 + width + 8 > right + FRAME ? mouseX - width - 16 : mouseX + 10;
        int y = Math.min(mouseY - 4, bottom - height);
        brush.fill(x, y, x + width + 8, y + height, INK);
        brush.fill(x + 1, y + 1, x + width + 7, y + height - 1, LABEL);
        for (int i = 0; i < lines.size(); i++) {
            brush.text(lines.get(i), x + 4, y + 4 + i * 11, i == lines.size() - 1 ? FADED_INK : INK);
        }
    }

    private static Island nearestIsland(Terrain terrain, int x, int z) {
        Island nearest = null;
        double best = 640;
        for (int i = -1; i <= 1; i++) {
            for (int j = -1; j <= 1; j++) {
                Island island = terrain.land().island(Skerries.cell(x) + i, Skerries.cell(z) + j);
                double distance = island == null ? best : Math.hypot(island.x() - x, island.z() - z);
                if (distance < best) {
                    best = distance;
                    nearest = island;
                }
            }
        }
        return nearest;
    }
}
