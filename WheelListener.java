package pl.kolofortuny;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class WheelListener implements Listener {
    private final KoloFortuny plugin;
    private final WheelManager wheels;
    private final Map<UUID, Integer> lastClick = new HashMap<>();

    public WheelListener(KoloFortuny plugin, WheelManager wheels) {
        this.plugin = plugin;
        this.wheels = wheels;
    }

    private void spin(Player p, Wheel w) {
        int now = Bukkit.getCurrentTick();
        Integer last = lastClick.get(p.getUniqueId());
        if (last != null && now - last < 4) return;
        lastClick.put(p.getUniqueId(), now);

        if (!p.hasPermission("kolo.spin")) {
            p.sendMessage(Texts.legacy(plugin.getConfig().getString("messages.no-permission", "&cNie masz uprawnień.")));
            return;
        }
        wheels.startSpin(w, p);
    }

    /** Prawy klik w koło. */
    @EventHandler(ignoreCancelled = true)
    public void onInteract(PlayerInteractEntityEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        Wheel w = wheels.getByInteraction(e.getRightClicked().getUniqueId());
        if (w == null) return;
        e.setCancelled(true);
        spin(e.getPlayer(), w);
    }

    /** Lewy klik w koło. */
    @EventHandler(ignoreCancelled = true)
    public void onAttack(EntityDamageByEntityEvent e) {
        Wheel w = wheels.getByInteraction(e.getEntity().getUniqueId());
        if (w == null) return;
        e.setCancelled(true);
        if (e.getDamager() instanceof Player p) spin(p, w);
    }

    // ------------------------------------------------------------------ okno edycji

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        Inventory top = e.getView().getTopInventory();
        if (!(top.getHolder() instanceof EditorHolder h)) return;
        Wheel w = wheels.get(h.wheelId);
        if (w == null) {
            e.setCancelled(true);
            return;
        }
        if (e.getClickedInventory() == top && e.getSlot() >= w.slots) {
            e.setCancelled(true);
            return;
        }
        if (e.getAction() == InventoryAction.COLLECT_TO_CURSOR) e.setCancelled(true);
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        Inventory top = e.getView().getTopInventory();
        if (!(top.getHolder() instanceof EditorHolder h)) return;
        Wheel w = wheels.get(h.wheelId);
        if (w == null) {
            e.setCancelled(true);
            return;
        }
        for (int raw : e.getRawSlots()) {
            if (raw < top.getSize() && raw >= w.slots) {
                e.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        Inventory inv = e.getInventory();
        if (!(inv.getHolder() instanceof EditorHolder h)) return;
        Wheel w = wheels.get(h.wheelId);
        if (w == null) return;
        ItemStack[] items = new ItemStack[w.slots];
        for (int i = 0; i < Math.min(w.slots, inv.getSize()); i++) {
            ItemStack it = inv.getItem(i);
            items[i] = (it == null || it.getType().isAir()) ? null : it.clone();
        }
        wheels.setItems(w, items);
    }
}
