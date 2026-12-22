package pl.kolofortuny;

import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class KoloFortuny extends JavaPlugin {
    private WheelManager wheels;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        wheels = new WheelManager(this);
        wheels.load();

        WheelCommand cmd = new WheelCommand(this, wheels);
        PluginCommand pc = getCommand("kolo");
        if (pc != null) {
            pc.setExecutor(cmd);
            pc.setTabCompleter(cmd);
        }
        Bukkit.getPluginManager().registerEvents(new WheelListener(this, wheels), this);
        wheels.startTask();
        getLogger().info("KoloFortuny włączony. Kół: " + wheels.count());
    }

    @Override
    public void onDisable() {
        if (wheels != null) wheels.shutdown();
    }

    public void reloadAll() {
        reloadConfig();
        wheels.refreshAll();
    }
}
