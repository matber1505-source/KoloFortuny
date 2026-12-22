package pl.kolofortuny;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;

import java.util.UUID;

public class Wheel {
    final String id;
    String worldName;
    double x, y, z;      // środek koła
    double nx, nz;       // poziomy wektor w stronę, w którą patrzy przód koła
    double radius;
    int slots;
    double angle;        // aktualny obrót w stopniach (zgodnie z ruchem wskazówek zegara)
    String title;        // null = domyślny z configu
    ItemStack[] items;   // przedmioty w kolejnych miejscach (0 = góra, dalej zgodnie z zegarem)

    // ---- runtime ----
    BlockDisplay[] segs;
    ItemDisplay[] itemDisp;
    BlockDisplay[] spokes;
    BlockDisplay hub;
    BlockDisplay pointer;
    TextDisplay titleDisp;
    Interaction click;

    boolean spinning;
    int spinStart;
    int spinDuration;
    double spinFrom;
    double spinDelta;
    int spinTarget;
    UUID spinner;

    public Wheel(String id) {
        this.id = id;
    }

    World world() { return Bukkit.getWorld(worldName); }
}
