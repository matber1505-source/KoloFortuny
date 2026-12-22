package pl.kolofortuny;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextReplacementConfig;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public class WheelManager {
    private static final float THICK = 0.12f;
    private static final int SPOKES = 8;

    private final KoloFortuny plugin;
    private final File file;
    private final Map<String, Wheel> wheels = new LinkedHashMap<>();
    private final Map<UUID, Wheel> byInteraction = new java.util.HashMap<>();
    private BukkitTask task;

    public WheelManager(KoloFortuny plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "wheels.yml");
    }

    // ------------------------------------------------------------------ storage

    public void load() {
        wheels.clear();
        if (!file.exists()) return;
        YamlConfiguration y = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection sec = y.getConfigurationSection("wheels");
        if (sec == null) return;
        for (String id : sec.getKeys(false)) {
            ConfigurationSection s = sec.getConfigurationSection(id);
            if (s == null) continue;
            Wheel w = new Wheel(id);
            w.worldName = s.getString("world", "world");
            w.x = s.getDouble("x");
            w.y = s.getDouble("y");
            w.z = s.getDouble("z");
            w.nx = s.getDouble("nx", 0);
            w.nz = s.getDouble("nz", 1);
            w.radius = s.getDouble("radius", 2.5);
            w.slots = Math.max(3, s.getInt("slots", 12));
            w.angle = s.getDouble("angle", 0);
            w.title = s.getString("title");
            w.items = new ItemStack[w.slots];
            ConfigurationSection its = s.getConfigurationSection("items");
            if (its != null) {
                for (String key : its.getKeys(false)) {
                    try {
                        int i = Integer.parseInt(key);
                        if (i >= 0 && i < w.slots) w.items[i] = its.getItemStack(key);
                    } catch (NumberFormatException ignored) { }
                }
            }
            wheels.put(id.toLowerCase(), w);
        }
    }

    public void save() {
        YamlConfiguration y = new YamlConfiguration();
        for (Wheel w : wheels.values()) {
            String b = "wheels." + w.id;
            y.set(b + ".world", w.worldName);
            y.set(b + ".x", w.x);
            y.set(b + ".y", w.y);
            y.set(b + ".z", w.z);
            y.set(b + ".nx", w.nx);
            y.set(b + ".nz", w.nz);
            y.set(b + ".radius", w.radius);
            y.set(b + ".slots", w.slots);
            y.set(b + ".angle", w.angle % 360.0);
            if (w.title != null) y.set(b + ".title", w.title);
            for (int i = 0; i < w.slots; i++) {
                if (w.items[i] != null) y.set(b + ".items." + i, w.items[i]);
            }
        }
        try {
            plugin.getDataFolder().mkdirs();
            y.save(file);
        } catch (IOException ex) {
            plugin.getLogger().severe("Nie udało się zapisać wheels.yml: " + ex.getMessage());
        }
    }

    // ------------------------------------------------------------------ lookup

    public Wheel get(String id) { return id == null ? null : wheels.get(id.toLowerCase()); }
    public java.util.Set<String> ids() { return wheels.keySet(); }
    public Wheel getByInteraction(UUID id) { return byInteraction.get(id); }
    public int count() { return wheels.size(); }

    // ------------------------------------------------------------------ create / edit

    /** Ustawia środek i kierunek koła tak, żeby stało przed graczem i było do niego zwrócone. */
    private void placeInFront(Wheel w, Player p) {
        Location loc = p.getLocation();
        double yaw = Math.toRadians(loc.getYaw());
        double fx = -Math.sin(yaw);
        double fz = Math.cos(yaw);
        double dist = plugin.getConfig().getDouble("spawn-distance", 3.0);
        w.worldName = loc.getWorld().getName();
        w.x = loc.getX() + fx * dist;
        w.z = loc.getZ() + fz * dist;
        w.y = loc.getY() + w.radius + 0.15;
        w.nx = -fx;
        w.nz = -fz;
    }

    public Wheel create(String id, Player p, int slots, double radius) {
        Wheel w = new Wheel(id);
        w.slots = slots;
        w.radius = radius;
        w.items = new ItemStack[slots];
        w.angle = 0;
        placeInFront(w, p);
        wheels.put(id.toLowerCase(), w);
        save();
        spawnAll(w);
        return w;
    }

    public void moveHere(Wheel w, Player p) {
        removeAll(w);
        placeInFront(w, p);
        save();
        spawnAll(w);
    }

    public void delete(Wheel w) {
        removeAll(w);
        wheels.remove(w.id.toLowerCase());
        save();
    }

    public void resize(Wheel w, int slots) {
        ItemStack[] n = new ItemStack[slots];
        for (int i = 0; i < Math.min(slots, w.items.length); i++) n[i] = w.items[i];
        removeAll(w);
        w.slots = slots;
        w.items = n;
        w.angle = 0;
        save();
        spawnAll(w);
    }

    public void setRadius(Wheel w, double radius) {
        double bottom = w.y - w.radius;
        removeAll(w);
        w.radius = radius;
        w.y = bottom + radius;
        save();
        spawnAll(w);
    }

    public void setTitle(Wheel w, String title) {
        w.title = title;
        save();
        if (w.titleDisp != null && w.titleDisp.isValid()) w.titleDisp.text(Texts.legacy(titleOf(w)));
    }

    private String titleOf(Wheel w) {
        return w.title != null ? w.title : plugin.getConfig().getString("default-title", "&6KOŁO FORTUNY");
    }

    public void setItems(Wheel w, ItemStack[] items) {
        w.items = items;
        removeItems(w);
        spawnItems(w);
        applyTransforms(w, 0);
        save();
    }

    public void openEditor(Player p, Wheel w) {
        int size = Math.min(54, ((w.slots + 8) / 9) * 9);
        EditorHolder holder = new EditorHolder(w.id);
        Inventory inv = Bukkit.createInventory(holder, size, Component.text("Koło Fortuny: " + w.id));
        holder.inventory = inv;
        for (int i = 0; i < w.slots; i++) {
            if (w.items[i] != null) inv.setItem(i, w.items[i].clone());
        }
        ItemStack filler = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta meta = filler.getItemMeta();
        meta.displayName(Component.text(" "));
        filler.setItemMeta(meta);
        for (int i = w.slots; i < size; i++) inv.setItem(i, filler.clone());
        p.openInventory(inv);
    }

    // ------------------------------------------------------------------ tick

    public void startTask() {
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 1L);
    }

    public void shutdown() {
        if (task != null) task.cancel();
        for (Wheel w : wheels.values()) removeAll(w);
        save();
    }

    public void refreshAll() {
        for (Wheel w : wheels.values()) {
            if (!w.spinning) removeAll(w);
        }
    }

    private boolean valid(Entity e) { return e != null && e.isValid(); }

    private void tick() {
        int now = Bukkit.getCurrentTick();
        for (Wheel w : new ArrayList<>(wheels.values())) {
            try {
                World world = w.world();
                if (world == null) continue;
                if (!world.isChunkLoaded(((int) Math.floor(w.x)) >> 4, ((int) Math.floor(w.z)) >> 4)) continue;
                if (!valid(w.hub) || !valid(w.click)) {
                    removeAll(w);
                    spawnAll(w);
                }
                if (w.spinning) updateSpin(w, now);
            } catch (Exception ex) {
                plugin.getLogger().warning("Błąd w kole " + w.id + ": " + ex);
            }
        }
    }

    // ------------------------------------------------------------------ spin

    public boolean startSpin(Wheel w, Player p) {
        if (w.spinning) {
            if (p != null) p.sendActionBar(Texts.legacy(plugin.getConfig().getString("messages.spinning", "&cKoło już się kręci!")));
            return false;
        }
        List<Integer> filled = new ArrayList<>();
        for (int i = 0; i < w.slots; i++) if (w.items[i] != null) filled.add(i);
        if (filled.isEmpty()) {
            if (p != null) p.sendMessage(Texts.legacy(plugin.getConfig().getString("messages.empty", "&cKoło jest puste.")));
            return false;
        }
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        int k = filled.get(rnd.nextInt(filled.size()));
        double step = 360.0 / w.slots;
        // koło zatrzymuje się dokładnie tak, że środek wylosowanego miejsca jest pod wskaźnikiem
        double targetMod = mod(-k * step, 360.0);
        double startMod = mod(w.angle, 360.0);
        int minT = Math.max(1, plugin.getConfig().getInt("spin.min-turns", 3));
        int maxT = Math.max(minT, plugin.getConfig().getInt("spin.max-turns", 5));
        int turns = rnd.nextInt(minT, maxT + 1);

        w.spinFrom = startMod;
        w.spinDelta = mod(targetMod - startMod, 360.0) + 360.0 * turns;
        w.spinStart = Bukkit.getCurrentTick();
        w.spinDuration = Math.max(20, plugin.getConfig().getInt("spin.duration-ticks", 140));
        w.spinTarget = k;
        w.spinner = p == null ? null : p.getUniqueId();
        w.angle = startMod;
        w.spinning = true;
        return true;
    }

    private void updateSpin(Wheel w, int now) {
        double t = Math.min(1.0, (now - w.spinStart) / (double) w.spinDuration);
        double e = 1.0 - Math.pow(1.0 - t, 3);
        double prev = w.angle;
        w.angle = w.spinFrom + w.spinDelta * e;
        applyTransforms(w, 1);

        double step = 360.0 / w.slots;
        if (Math.floor(w.angle / step + 0.5) != Math.floor(prev / step + 0.5)) {
            float pitch = (float) (0.7 + 0.8 * (1.0 - t));
            play(center(w), Sound.BLOCK_NOTE_BLOCK_HAT, 0.6f, pitch);
        }
        if (t >= 1.0) finishSpin(w);
    }

    private void finishSpin(Wheel w) {
        w.spinning = false;
        w.angle = mod(w.angle, 360.0);
        applyTransforms(w, 0);
        save();

        int k = w.spinTarget;
        ItemStack prize = w.items[k] == null ? null : w.items[k].clone();
        if (prize == null) return;

        final ItemDisplay glow = w.itemDisp == null ? null : w.itemDisp[k];
        if (valid(glow)) {
            glow.setGlowing(true);
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (glow.isValid()) glow.setGlowing(false);
            }, 80L);
        }

        World world = w.world();
        Location top = center(w).add(0, w.radius, 0);
        if (world != null) {
            world.spawnParticle(Particle.TOTEM_OF_UNDYING, top, 40, 0.5, 0.4, 0.5, 0.3);
            world.spawnParticle(Particle.END_ROD, top, 30, 0.6, 0.4, 0.6, 0.1);
        }
        play(center(w), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.2f, 1.0f);

        Player p = w.spinner == null ? null : Bukkit.getPlayer(w.spinner);
        String name = "Nieznany";
        if (p != null && p.isOnline()) {
            name = p.getName();
            Map<Integer, ItemStack> left = p.getInventory().addItem(prize);
            for (ItemStack rest : left.values()) p.getWorld().dropItemNaturally(p.getLocation(), rest);
        } else if (world != null) {
            world.dropItemNaturally(top.clone().subtract(0, w.radius, 0), prize);
        }

        Component itemName = Texts.itemName(prize);
        if (prize.getAmount() > 1) itemName = itemName.append(Component.text(" x" + prize.getAmount()));
        String raw = plugin.getConfig().getString("messages.win", "&6[Koło Fortuny] &fGracz &e{player} &fwylosował &d{item}&f!");
        Component msg = Texts.legacy(raw)
                .replaceText(TextReplacementConfig.builder().matchLiteral("{player}")
                        .replacement(Component.text(name)).build())
                .replaceText(TextReplacementConfig.builder().matchLiteral("{item}")
                        .replacement(itemName).build());
        Bukkit.broadcast(msg);
    }

    // ------------------------------------------------------------------ helpers

    private static double mod(double a, double m) {
        double r = a % m;
        return r < 0 ? r + m : r;
    }

    private Location center(Wheel w) { return new Location(w.world(), w.x, w.y, w.z); }

    private void play(Location loc, Sound sound, float volume, float pitch) {
        if (!plugin.getConfig().getBoolean("sounds.enabled", true)) return;
        World world = loc.getWorld();
        if (world == null) return;
        float mult = (float) plugin.getConfig().getDouble("sounds.volume", 1.0);
        world.playSound(loc, sound, SoundCategory.BLOCKS, volume * mult, pitch);
    }

    private TextColor pointerColor() {
        String c = plugin.getConfig().getString("pointer.color", "white");
        if (c.startsWith("#")) {
            TextColor tc = TextColor.fromHexString(c);
            if (tc != null) return tc;
        }
        NamedTextColor named = NamedTextColor.NAMES.value(c.toLowerCase(Locale.ROOT));
        return named != null ? named : NamedTextColor.WHITE;
    }

    private Material mat(String path, Material def) {
        Material m = Material.matchMaterial(plugin.getConfig().getString(path, def.name()));
        return (m != null && m.isBlock()) ? m : def;
    }

    private List<Material> palette() {
        List<Material> list = new ArrayList<>();
        for (String name : plugin.getConfig().getStringList("colors.palette")) {
            Material m = Material.matchMaterial(name);
            if (m != null && m.isBlock()) list.add(m);
        }
        if (list.size() < 3) {
            list = new ArrayList<>(List.of(
                    Material.RED_CONCRETE, Material.ORANGE_CONCRETE, Material.YELLOW_CONCRETE,
                    Material.LIME_CONCRETE, Material.GREEN_CONCRETE, Material.CYAN_CONCRETE,
                    Material.LIGHT_BLUE_CONCRETE, Material.BLUE_CONCRETE, Material.PURPLE_CONCRETE,
                    Material.MAGENTA_CONCRETE, Material.PINK_CONCRETE));
        }
        return list;
    }

    /** Każde miejsce w innym kolorze z palety; ostatnie nigdy nie ma koloru pierwszego. */
    private Material colorFor(int i, int n) {
        List<Material> pal = palette();
        int p = pal.size();
        int idx = i % p;
        if (i == n - 1 && n > 1 && idx == 0) idx = 1;
        return pal.get(idx);
    }

    // ------------------------------------------------------------------ spawn / remove

    private BlockDisplay spawnBlock(World world, Location loc, Material m) {
        return world.spawn(loc, BlockDisplay.class, d -> {
            d.setBlock(Bukkit.createBlockData(m));
            d.setPersistent(false);
            d.setBrightness(new Display.Brightness(15, 15));
        });
    }

    private void spawnAll(Wheel w) {
        World world = w.world();
        if (world == null) return;
        Location base = center(w);

        w.segs = new BlockDisplay[w.slots];
        for (int i = 0; i < w.slots; i++) w.segs[i] = spawnBlock(world, base, colorFor(i, w.slots));
        w.spokes = new BlockDisplay[SPOKES];
        for (int j = 0; j < SPOKES; j++) w.spokes[j] = spawnBlock(world, base, mat("colors.spoke", Material.GOLD_BLOCK));
        w.hub = spawnBlock(world, base, mat("colors.hub", Material.COPPER_BLOCK));
        spawnItems(w);

        // wskaźnik (▼) i napis wiszą nad kołem, bez nachodzenia na pasy i przedmioty
        float ptrScale = (float) plugin.getConfig().getDouble("pointer.scale", 4.0);
        double ptrHeight = 0.18 * ptrScale;
        Location pl = base.clone().add(0, w.radius + 0.15 + ptrHeight / 2.0, 0);
        w.pointer = world.spawn(pl, TextDisplay.class, t -> {
            t.text(Component.text(plugin.getConfig().getString("pointer.symbol", "▼"), pointerColor()));
            t.setBillboard(Display.Billboard.CENTER);
            t.setPersistent(false);
            t.setDefaultBackground(false);
            t.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            t.setShadowed(true);
            t.setTransformation(new Transformation(
                    new Vector3f(), new Quaternionf(), new Vector3f(ptrScale), new Quaternionf()));
        });

        Location tl = base.clone().add(0, w.radius + 0.15 + ptrHeight + 0.35, 0);
        w.titleDisp = world.spawn(tl, TextDisplay.class, t -> {
            t.text(Texts.legacy(titleOf(w)));
            t.setBillboard(Display.Billboard.CENTER);
            t.setPersistent(false);
            t.setDefaultBackground(false);
            t.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            t.setShadowed(true);
        });

        float width = (float) (w.radius * 1.8);
        float height = (float) (w.radius * 2.0);
        w.click = world.spawn(base.clone().add(0, -w.radius, 0), Interaction.class, i -> {
            i.setInteractionWidth(width);
            i.setInteractionHeight(height);
            i.setResponsive(true);
            i.setPersistent(false);
        });
        byInteraction.put(w.click.getUniqueId(), w);

        applyTransforms(w, 0);
    }

    private void spawnItems(Wheel w) {
        World world = w.world();
        if (world == null) return;
        Location base = center(w);
        w.itemDisp = new ItemDisplay[w.slots];
        for (int i = 0; i < w.slots; i++) {
            if (w.items[i] == null) continue;
            ItemStack icon = w.items[i].clone();
            icon.setAmount(1);
            w.itemDisp[i] = world.spawn(base, ItemDisplay.class, d -> {
                d.setItemStack(icon);
                d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
                d.setBillboard(Display.Billboard.FIXED);
                d.setPersistent(false);
                d.setBrightness(new Display.Brightness(15, 15));
            });
        }
    }

    private void removeItems(Wheel w) {
        if (w.itemDisp != null) {
            for (ItemDisplay d : w.itemDisp) if (d != null) d.remove();
        }
        w.itemDisp = new ItemDisplay[w.slots];
    }

    private void removeAll(Wheel w) {
        if (w.segs != null) for (BlockDisplay d : w.segs) if (d != null) d.remove();
        if (w.spokes != null) for (BlockDisplay d : w.spokes) if (d != null) d.remove();
        if (w.itemDisp != null) for (ItemDisplay d : w.itemDisp) if (d != null) d.remove();
        if (w.hub != null) w.hub.remove();
        if (w.pointer != null) w.pointer.remove();
        if (w.titleDisp != null) w.titleDisp.remove();
        if (w.click != null) {
            byInteraction.remove(w.click.getUniqueId());
            w.click.remove();
        }
        w.segs = null;
        w.spokes = null;
        w.itemDisp = null;
        w.hub = null;
        w.pointer = null;
        w.titleDisp = null;
        w.click = null;
    }

    // ------------------------------------------------------------------ geometry

    private static Quaternionf basis(Vector3f x, Vector3f y, Vector3f z) {
        Matrix3f m = new Matrix3f(x.x, x.y, x.z, y.x, y.y, y.z, z.x, z.y, z.z);
        return new Quaternionf().setFromNormalized(m);
    }

    private static Vector3f comb(Vector3f a, double ca, Vector3f b, double cb) {
        return new Vector3f(a).mul((float) ca).add(new Vector3f(b).mul((float) cb));
    }

    private static void push(Display d, Transformation tr, int interp) {
        if (d == null || !d.isValid()) return;
        if (interp > 0) {
            d.setInterpolationDelay(0);
            d.setInterpolationDuration(interp);
        }
        d.setTransformation(tr);
    }

    /** Prostopadłościan o środku w 'center' i osiach x,y,z (w świecie) o rozmiarach sx,sy,sz. */
    private static void setBox(Display d, Vector3f center, Vector3f x, Vector3f y, Vector3f z,
                               float sx, float sy, float sz, int interp) {
        Quaternionf q = basis(x, y, z);
        Vector3f half = new Vector3f(x).mul(sx / 2f).add(new Vector3f(y).mul(sy / 2f)).add(new Vector3f(z).mul(sz / 2f));
        Vector3f t = new Vector3f(center).sub(half);
        push(d, new Transformation(t, q, new Vector3f(sx, sy, sz), new Quaternionf()), interp);
    }

    /** Ustawia wszystkie obracające się elementy koła według aktualnego kąta w.angle. */
    private void applyTransforms(Wheel w, int interp) {
        if (w.segs == null) return;
        double R = w.radius;
        double rIn = R * 0.5;
        double len = R - rIn;
        double rMid = (rIn + R) / 2.0;
        double step = 2 * Math.PI / w.slots;
        // pasy stykają się na wewnętrznym brzegu i się nie nakładają (koniec z migotaniem pikseli)
        float barWidth = (float) Math.min(len, 2 * Math.PI * rIn / w.slots * 0.98);
        double rItem = rMid + len * 0.12;
        float itemSize = (float) Math.max(0.28, Math.min(len * 0.5, 2 * Math.PI * rItem / w.slots * 0.85));
        double phi = Math.toRadians(w.angle);

        Vector3f up = new Vector3f(0, 1, 0);
        Vector3f n = new Vector3f((float) w.nx, 0, (float) w.nz);
        Vector3f right = new Vector3f(n.z, 0, -n.x);   // prawa strona patrzącego na koło

        for (int i = 0; i < w.slots; i++) {
            double th = Math.PI / 2 - i * step - phi;
            double c = Math.cos(th), s = Math.sin(th);
            Vector3f rad = comb(right, c, up, s);
            Vector3f tan = comb(right, -s, up, c);

            // sąsiednie pasy leżą na lekko różnej głębokości, więc nigdy nie są w tej samej płaszczyźnie
            int level = (w.slots % 2 == 1 && i == w.slots - 1) ? 2 : (i % 2);
            float zOff = level * 0.02f;
            Vector3f ctr = new Vector3f(rad).mul((float) rMid).add(new Vector3f(n).mul(zOff));
            setBox(w.segs[i], ctr, rad, tan, n, (float) len, barWidth, THICK, interp);

            ItemDisplay icon = w.itemDisp == null ? null : w.itemDisp[i];
            if (icon != null) {
                // wszystkie przedmioty (też bloki) płasko na pasie, jak zwykłe ikony
                float lift = zOff + THICK / 2f + 0.05f;
                Vector3f pos = new Vector3f(rad).mul((float) rItem).add(new Vector3f(n).mul(lift));
                Vector3f ix = comb(right, s, up, -c);          // "prawo" obrazka = styczna zgodnie z zegarem
                Quaternionf q = basis(ix, rad, n);
                push(icon, new Transformation(pos, q, new Vector3f(itemSize, itemSize, 0.03f), new Quaternionf()), interp);
            }
        }

        double r0 = 0.3;
        double r1 = rIn + 0.05;
        for (int j = 0; j < SPOKES; j++) {
            double th = Math.PI / 2 - j * (2 * Math.PI / SPOKES) - phi;
            double c = Math.cos(th), s = Math.sin(th);
            Vector3f rad = comb(right, c, up, s);
            Vector3f tan = comb(right, -s, up, c);
            Vector3f ctr = new Vector3f(rad).mul((float) ((r0 + r1) / 2.0));
            // szprychy są cieńsze niż pasy, więc ich ścianki nie leżą w tej samej płaszczyźnie co pasy
            setBox(w.spokes[j], ctr, rad, tan, n, (float) (r1 - r0), 0.1f, 0.1f, interp);
        }

        double th = Math.PI / 2 - phi;
        Vector3f hx = comb(right, Math.cos(th), up, Math.sin(th));
        Vector3f hy = comb(right, -Math.sin(th), up, Math.cos(th));
        setBox(w.hub, new Vector3f(), hx, hy, n, 0.9f, 0.9f, 0.5f, interp);
    }
}
