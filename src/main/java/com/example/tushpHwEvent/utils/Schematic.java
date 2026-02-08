package com.example.tushpHwEvent.utils;

import org.bukkit.block.data.BlockData;

import java.util.HashMap;
import java.util.Map;

public class Schematic {

    private final String name;
    private final int sizeX;
    private final int sizeY;
    private final int sizeZ;
    private final BlockData[][][] blocks;

    // НОВОЕ: Хранение текста табличек
    // Ключ: "x,y,z", Значение: [line0, line1, line2, line3]
    private final Map<String, String[]> signTexts;

    public Schematic(String name, int sizeX, int sizeY, int sizeZ) {
        this.name = name;
        this.sizeX = sizeX;
        this.sizeY = sizeY;
        this.sizeZ = sizeZ;
        this.blocks = new BlockData[sizeX][sizeY][sizeZ];
        this.signTexts = new HashMap<>();
    }

    public void setBlock(int x, int y, int z, BlockData blockData) {
        if (isValidPosition(x, y, z)) {
            blocks[x][y][z] = blockData;
        }
    }

    public BlockData getBlock(int x, int y, int z) {
        if (isValidPosition(x, y, z)) {
            return blocks[x][y][z];
        }
        return null;
    }

    /**
     * НОВЫЙ МЕТОД: Сохраняет текст таблички
     */
    public void setSignText(String coords, String[] lines) {
        if (lines != null && lines.length == 4) {
            signTexts.put(coords, lines);
        }
    }

    /**
     * НОВЫЙ МЕТОД: Получает текст таблички
     */
    public String[] getSignText(String coords) {
        return signTexts.get(coords);
    }

    /**
     * НОВЫЙ МЕТОД: Получает все тексты табличек
     */
    public Map<String, String[]> getSignTexts() {
        return signTexts;
    }

    private boolean isValidPosition(int x, int y, int z) {
        return x >= 0 && x < sizeX && y >= 0 && y < sizeY && z >= 0 && z < sizeZ;
    }

    public String getName() {
        return name;
    }

    public int getSizeX() {
        return sizeX;
    }

    public int getSizeY() {
        return sizeY;
    }

    public int getSizeZ() {
        return sizeZ;
    }
}