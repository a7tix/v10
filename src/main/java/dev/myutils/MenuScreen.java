package dev.myutils;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.*;

public class MenuScreen extends Screen {
    private sealed interface Option {}
    private record Flag(String name, BooleanSupplier get, Runnable flip) implements Option {}
    private record Slider(String name, int min, int max, int step, IntSupplier get, IntConsumer set) implements Option {}
    private record Field(String name, Supplier<String> get, Consumer<String> set, boolean number) implements Option {}
    private record Button(Supplier<String> name, Runnable run) implements Option {}
    private record Module(String category, String name, BooleanSupplier on, Runnable toggle, List<Option> options) {}

    private static final String[] CATEGORIES = {"Utils", "Auto", "Misc", "Player", "World"};
    private static final int W = 420, H = 230, ROW = 26, OPT = 28, ACCENT = 0xFF8B5CF6;
    private static String selected = "Utils";

    private String search = "";
    private String opened;     // модуль, чьи настройки показаны
    private Field typing;      // поле, в которое идёт ввод; null — поиск

    public MenuScreen() {
        super(Text.literal("MyUtils"));
    }

    private static List<Module> modules() {
        Config c = MyUtils.config;
        return List.of(
            new Module("Utils", "ElytraSwap", () -> c.elytraSwap, () -> c.elytraSwap ^= true, List.of()),
            new Module("Utils", "FullBright", () -> c.fullBright, () -> c.fullBright ^= true, List.of()),
            new Module("Utils", "AutoSprint", () -> c.autoSprint, () -> c.autoSprint ^= true, List.of()),
            new Module("Utils", "MiddleClick", () -> c.middleClick, () -> c.middleClick ^= true, List.of(
                new Flag("Safe Mode", () -> c.safeMode, () -> c.safeMode ^= true),
                new Slider("Delay, мс", 0, 1000, 50, () -> c.delayMs, v -> c.delayMs = v))),
            new Module("Auto", "AutoTool", () -> c.autoTool, () -> c.autoTool ^= true, List.of()),
            new Module("Auto", "AutoRespawn", () -> c.autoRespawn, () -> c.autoRespawn ^= true, List.of()),
            new Module("Misc", "ToolSaver", () -> c.toolSaver, () -> c.toolSaver ^= true, List.of(
                new Slider("Прочность", 1, 5000, 1, () -> c.saverLimit, v -> c.saverLimit = v),
                new Field("Точное число", () -> String.valueOf(c.saverLimit),
                        v -> c.saverLimit = Math.max(1, Math.min(5000, Features.parse(v))), true))),
            new Module("Misc", "SlotLock", () -> c.slotLock, () -> c.slotLock ^= true, List.of()),
            new Module("Misc", "MotionBlur", () -> c.motionBlur, () -> c.motionBlur ^= true, List.of(
                new Slider("Сила (x0.01)", 1, 200, 1, () -> c.blurAmount, v -> c.blurAmount = v))),
            new Module("Player", "DeathCoords", () -> c.deathCoords, () -> c.deathCoords ^= true, List.of(
                new Flag("В общий чат", () -> c.deathPublic, () -> c.deathPublic ^= true))),
            new Module("Player", "AFKTimer", () -> c.afkTimer, () -> c.afkTimer ^= true, List.of()),
            new Module("Player", "NameProtect", () -> c.nameProtect, () -> c.nameProtect ^= true, List.of(
                new Field("Новый ник", () -> c.fakeName, v -> c.fakeName = v, false))),
            new Module("World", "Waypoints", () -> c.waypoints, () -> c.waypoints ^= true, List.of(
                new Button(() -> "Удалить последнюю (" + c.points.size() + ")", () -> {
                    if (!c.points.isEmpty()) c.points.remove(c.points.size() - 1);
                }),
                new Button(() -> "Удалить все", () -> c.points.clear()))),
            new Module("World", "PortalCalc", () -> c.portalCalc, () -> c.portalCalc ^= true, List.of(
                new Field("Цель X", () -> c.portalX, v -> c.portalX = v, true),
                new Field("Цель Z", () -> c.portalZ, v -> c.portalZ = v, true),
                new Button(Features::portal, () -> {}))));
    }

    private List<Module> visible() {
        List<Module> list = new ArrayList<>();
        for (Module m : modules()) {
            boolean match = search.isEmpty() ? m.category().equals(selected)
                    : m.name().toLowerCase().contains(search.toLowerCase());
            if (match) list.add(m);
        }
        return list;
    }

    private Module openedModule() {
        for (Module m : visible()) if (m.name().equals(opened)) return m;
        return null;
    }

    private int left() { return (width - W) / 2; }
    private int top() { return (height - H) / 2; }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        int x = left(), y = top();
        box(ctx, x, y, W, H, 0xF0101014);
        box(ctx, x + 8, y + 8, 150, 18, 0xFF1B1B22);
        String shown = search.isEmpty() ? "§7Поиск..." : search + (typing == null ? "_" : "");
        ctx.drawTextWithShadow(textRenderer, shown, x + 14, y + 13, 0xFFFFFFFF);

        for (int i = 0; i < CATEGORIES.length; i++) {
            boolean active = search.isEmpty() && CATEGORIES[i].equals(selected);
            if (active) box(ctx, x + 8, y + 36 + i * 22, 66, 18, 0xFF2A2140);
            ctx.drawTextWithShadow(textRenderer, CATEGORIES[i], x + 16, y + 41 + i * 22, active ? 0xFFFFFFFF : 0xFF8A8A96);
        }

        int my = y + 36;
        for (Module m : visible()) {
            box(ctx, x + 84, my, 150, ROW - 4, m.name().equals(opened) ? 0xFF2A2140 : 0xFF1B1B22);
            ctx.drawTextWithShadow(textRenderer, m.name(), x + 92, my + 7, 0xFFFFFFFF);
            pill(ctx, x + 204, my + 5, m.on().getAsBoolean());
            my += ROW;
        }

        Module module = openedModule();
        if (module == null || module.options().isEmpty()) {
            ctx.drawTextWithShadow(textRenderer, "§8ПКМ по функции: настройки", x + 250, y + 42, 0xFFFFFFFF);
            return;
        }
        int ox = x + 244, ow = W - 252, oy = y + 36;
        for (Option option : module.options()) {
            box(ctx, ox, oy, ow, OPT - 4, 0xFF17171D);
            if (option instanceof Flag flag) {
                ctx.drawTextWithShadow(textRenderer, flag.name(), ox + 8, oy + 8, 0xFFFFFFFF);
                pill(ctx, ox + ow - 30, oy + 6, flag.get().getAsBoolean());
            } else if (option instanceof Slider slider) {
                int filled = (ow - 16) * (slider.get().getAsInt() - slider.min()) / (slider.max() - slider.min());
                ctx.drawTextWithShadow(textRenderer, slider.name() + ": " + slider.get().getAsInt(), ox + 8, oy + 5, 0xFFFFFFFF);
                ctx.fill(ox + 8, oy + 18, ox + ow - 8, oy + 20, 0xFF3A3A44);
                ctx.fill(ox + 8, oy + 18, ox + 8 + filled, oy + 20, ACCENT);
            } else if (option instanceof Field field) {
                boolean focus = typing != null && typing.name().equals(field.name());
                ctx.drawTextWithShadow(textRenderer, field.name() + ": " + field.get().get() + (focus ? "_" : ""),
                        ox + 8, oy + 8, focus ? 0xFFC4B5FD : 0xFFFFFFFF);
            } else if (option instanceof Button button) {
                ctx.drawTextWithShadow(textRenderer, button.name().get(), ox + 8, oy + 8, 0xFFFFFFFF);
            }
            oy += OPT;
        }
    }

    private static void box(DrawContext ctx, int x, int y, int w, int h, int color) {
        ctx.fill(x + 2, y, x + w - 2, y + h, color);
        ctx.fill(x, y + 2, x + 2, y + h - 2, color);
        ctx.fill(x + w - 2, y + 2, x + w, y + h - 2, color);
    }

    private static void pill(DrawContext ctx, int x, int y, boolean on) {
        box(ctx, x, y, 22, 12, on ? ACCENT : 0xFF3A3A44);
        box(ctx, x + (on ? 12 : 2), y + 2, 8, 8, 0xFFFFFFFF);
    }

    private static boolean inside(double px, double py, int x, int y, int w, int h) {
        return px >= x && px < x + w && py >= y && py < y + h;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        int x = left(), y = top();
        double px = click.x(), py = click.y();
        Field focused = null;
        for (int i = 0; i < CATEGORIES.length; i++) {
            if (inside(px, py, x + 8, y + 36 + i * 22, 66, 18)) {
                selected = CATEGORIES[i];
                search = "";
                opened = null;
            }
        }
        int my = y + 36;
        for (Module m : visible()) {
            if (inside(px, py, x + 84, my, 150, ROW - 4)) {
                if (click.button() == 1) opened = m.name();
                else m.toggle().run();
            }
            my += ROW;
        }
        Module module = openedModule();
        if (module != null) {
            int ox = x + 244, ow = W - 252, oy = y + 36;
            for (Option option : module.options()) {
                if (inside(px, py, ox, oy, ow, OPT - 4)) {
                    if (option instanceof Flag flag) flag.flip().run();
                    else if (option instanceof Button button) button.run().run();
                    else if (option instanceof Field field) focused = field;
                    else if (option instanceof Slider s) {
                        double part = Math.max(0, Math.min(1, (px - ox - 8) / (ow - 16)));
                        int value = s.min() + (int) Math.round(part * (s.max() - s.min()) / s.step()) * s.step();
                        s.set().accept(value);
                    }
                }
                oy += OPT;
            }
        }
        typing = focused;
        MyUtils.config.save();
        return true;
    }

    private void type(String text) {
        if (typing == null) search = text;
        else typing.set().accept(text);
    }

    private String current() {
        return typing == null ? search : typing.get().get();
    }

    @Override
    public boolean charTyped(CharInput input) {
        String next = current() + Character.toString(input.codepoint());
        if (typing != null && typing.number()) {
            // число: заменяем стартовый ноль, буквы не принимаем
            if (!next.matches("-?\\d{0,8}")) return true;
            if (next.startsWith("0") && next.length() > 1) next = next.substring(1);
        }
        if (next.length() <= 16) type(next);
        MyUtils.config.save();
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (MyUtils.menuKey.matchesKey(input)) {
            close();
            return true;
        }
        if (input.key() == GLFW.GLFW_KEY_BACKSPACE) {
            String text = current();
            if (!text.isEmpty()) type(text.substring(0, text.length() - 1));
            MyUtils.config.save();
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
