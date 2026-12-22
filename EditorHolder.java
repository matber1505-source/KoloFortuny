package pl.kolofortuny;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

/** Znacznik okna edycji koła. */
public class EditorHolder implements InventoryHolder {
    final String wheelId;
    Inventory inventory;

    public EditorHolder(String wheelId) {
        this.wheelId = wheelId;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
