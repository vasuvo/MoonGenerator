package io.vasuvo.moongenerator.preview;

import io.vasuvo.moongenerator.terrain.ChunkBuffer;
import io.vasuvo.moongenerator.terrain.MoonBlock;
import io.vasuvo.moongenerator.terrain.MoonTerrain;
import io.vasuvo.moongenerator.terrain.TerrainSettings;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.EnumMap;
import java.util.Map;

/**
 * Renders the terrain to PNGs without a server ({@code ./gradlew preview}):
 * <ul>
 *   <li>{@code map.png}: top-down, top block colour with hill shading</li>
 *   <li>{@code heights.png}: top-down heightmap (dark = low)</li>
 *   <li>{@code slice.png}: vertical cut along z = 0 (x across, y up), 2x vertical scale</li>
 * </ul>
 * Also prints block counts, so cave and ore density can be compared between tweaks.
 */
public final class TerrainPreview {
    private static final int MIN_Y = -64;
    private static final int MAX_Y = 320;

    private TerrainPreview() {
    }

    public static void main(String[] args) throws IOException {
        File out = new File(args.length > 0 ? args[0] : "build/preview");
        long seed = args.length > 1 ? Long.parseLong(args[1]) : 1234L;
        int size = args.length > 2 ? Integer.parseInt(args[2]) : 512;
        int chunks = Math.max(1, size / 16);
        int blocks = chunks * 16;
        int offset = chunks / 2;
        if (!out.isDirectory() && !out.mkdirs()) {
            throw new IOException("Cannot create " + out);
        }

        MoonTerrain terrain = new MoonTerrain(seed, TerrainSettings.defaults());
        int[] height = new int[blocks * blocks];
        MoonBlock[] top = new MoonBlock[blocks * blocks];
        MoonBlock[][] slice = new MoonBlock[blocks][MAX_Y - MIN_Y];
        Map<MoonBlock, Long> counts = new EnumMap<>(MoonBlock.class);
        int sliceChunkZ = offset; // grid column that holds world chunk z = 0

        long start = System.nanoTime();
        for (int gx = 0; gx < chunks; gx++) {
            for (int gz = 0; gz < chunks; gz++) {
                ChunkBuffer chunk = terrain.generateChunk(gx - offset, gz - offset, MIN_Y, MAX_Y);
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        int px = gx * 16 + x;
                        int pz = gz * 16 + z;
                        for (int y = MAX_Y - 1; y >= MIN_Y; y--) {
                            MoonBlock block = chunk.get(x, y, z);
                            counts.merge(block, 1L, Long::sum);
                            if (top[pz * blocks + px] == null && !block.isAir()) {
                                top[pz * blocks + px] = block;
                                height[pz * blocks + px] = y;
                            }
                            if (gz == sliceChunkZ && z == 0) {
                                slice[px][y - MIN_Y] = block;
                            }
                        }
                    }
                }
            }
        }
        double seconds = (System.nanoTime() - start) / 1e9;

        writeMap(out, blocks, height, top);
        writeHeights(out, blocks, height);
        writeSlice(out, blocks, slice);

        System.out.printf("Seed %d, %d x %d blocks (%d chunks) in %.2f s (%.1f ms/chunk)%n",
                seed, blocks, blocks, chunks * chunks, seconds, seconds * 1000 / (chunks * chunks));
        int min = Integer.MAX_VALUE;
        int max = Integer.MIN_VALUE;
        for (int h : height) {
            min = Math.min(min, h);
            max = Math.max(max, h);
        }
        System.out.println("Surface height range: " + min + " .. " + max);
        long total = (long) blocks * blocks * (MAX_Y - MIN_Y);
        counts.entrySet().stream()
                .sorted(Map.Entry.<MoonBlock, Long>comparingByValue().reversed())
                .forEach(e -> System.out.printf("  %-26s %10d  %6.3f%%%n", e.getKey(), e.getValue(), 100.0 * e.getValue() / total));
        System.out.println("Images written to " + out.getAbsolutePath());
    }

    private static void writeMap(File out, int blocks, int[] height, MoonBlock[] top) throws IOException {
        BufferedImage image = new BufferedImage(blocks, blocks, BufferedImage.TYPE_INT_RGB);
        for (int z = 0; z < blocks; z++) {
            for (int x = 0; x < blocks; x++) {
                int h = height[z * blocks + x];
                int west = x > 0 ? height[z * blocks + x - 1] : h;
                int north = z > 0 ? height[(z - 1) * blocks + x] : h;
                double shade = 1.0 + 0.12 * ((h - west) + (h - north));
                image.setRGB(x, z, scale(top[z * blocks + x].previewColor, Math.clamp(shade, 0.45, 1.5)));
            }
        }
        ImageIO.write(image, "png", new File(out, "map.png"));
    }

    private static void writeHeights(File out, int blocks, int[] height) throws IOException {
        int min = Integer.MAX_VALUE;
        int max = Integer.MIN_VALUE;
        for (int h : height) {
            min = Math.min(min, h);
            max = Math.max(max, h);
        }
        BufferedImage image = new BufferedImage(blocks, blocks, BufferedImage.TYPE_INT_RGB);
        for (int z = 0; z < blocks; z++) {
            for (int x = 0; x < blocks; x++) {
                int v = (int) Math.round(255.0 * (height[z * blocks + x] - min) / Math.max(1, max - min));
                image.setRGB(x, z, v << 16 | v << 8 | v);
            }
        }
        ImageIO.write(image, "png", new File(out, "heights.png"));
    }

    private static void writeSlice(File out, int blocks, MoonBlock[][] slice) throws IOException {
        int height = MAX_Y - MIN_Y;
        BufferedImage image = new BufferedImage(blocks, height * 2, BufferedImage.TYPE_INT_RGB);
        for (int x = 0; x < blocks; x++) {
            for (int y = 0; y < height; y++) {
                MoonBlock block = slice[x][y];
                int rgb = block == null || block == MoonBlock.AIR ? 0x10131C
                        : block == MoonBlock.CAVE_AIR ? 0x2A1F3D
                        : block.previewColor;
                int py = (height - 1 - y) * 2;
                image.setRGB(x, py, rgb);
                image.setRGB(x, py + 1, rgb);
            }
        }
        ImageIO.write(image, "png", new File(out, "slice.png"));
    }

    private static int scale(int rgb, double factor) {
        int r = (int) Math.clamp(((rgb >> 16) & 255) * factor, 0, 255);
        int g = (int) Math.clamp(((rgb >> 8) & 255) * factor, 0, 255);
        int b = (int) Math.clamp((rgb & 255) * factor, 0, 255);
        return r << 16 | g << 8 | b;
    }
}
