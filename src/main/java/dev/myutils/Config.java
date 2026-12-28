package dev.myutils;

import com.google.gson.Gson;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class Config {
    public record Waypoint(int x, int y, int z, String dimension) {}

    public boolean elytraSwap = true, fullBright, autoSprint, middleClick = true, safeMode;
    public int delayMs = 0;
    public boolean autoTool, autoRespawn, toolSaver, slotLock = true;
    public int saverLimit = 10;
    public boolean motionBlur;
    public int blurAmount = 100; // сотые доли: 1..200
    public boolean[] locked = new boolean[9];
    public boolean deathCoords = true, deathPublic, afkTimer, nameProtect, waypoints = true, portalCalc;
    public String fakeName = "Player", portalX = "0", portalZ = "0";
    public List<Waypoint> points = new ArrayList<>();

    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("myutils.json");

    static Config load() {
        try {
            Config c = new Gson().fromJson(Files.readString(FILE), Config.class);
            return c != null ? c : new Config();
        } catch (Exception e) {
            return new Config();
        }
    }

    public void save() {
        try {
            Files.writeString(FILE, new Gson().toJson(this));
        } catch (Exception e) {
            System.err.println("MyUtils: config not saved: " + e);
        }
    }
}
