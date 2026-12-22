package pl.kolofortuny;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

public class WheelCommand implements CommandExecutor, TabCompleter {
    private static final List<String> SUBS = Arrays.asList(
            "help", "create", "edit", "spin", "here", "slots", "radius", "title", "info", "list", "delete", "reload");
    private static final List<String> NEED_ID = Arrays.asList(
            "edit", "spin", "here", "slots", "radius", "title", "info", "delete");

    private final KoloFortuny plugin;
    private final WheelManager wheels;

    public WheelCommand(KoloFortuny plugin, WheelManager wheels) {
        this.plugin = plugin;
        this.wheels = wheels;
    }

    private void say(CommandSender s, String text) {
        s.sendMessage(Texts.legacy("&6[Koło] &f" + text));
    }

    private Player needPlayer(CommandSender s) {
        if (s instanceof Player p) return p;
        say(s, "&cTa komenda jest tylko dla graczy.");
        return null;
    }

    private void help(CommandSender s) {
        say(s, "Komendy:");
        s.sendMessage(Texts.legacy("&e/kolo create <id> <miejsca> [promień] &7- stwórz koło przed sobą"));
        s.sendMessage(Texts.legacy("&e/kolo edit <id> &7- okno, w którym wkładasz nagrody w poszczególne miejsca"));
        s.sendMessage(Texts.legacy("&e/kolo spin <id> &7- zakręć kołem (gracze klikają w koło)"));
        s.sendMessage(Texts.legacy("&e/kolo here <id> &7- przenieś koło przed siebie i zwróć do siebie"));
        s.sendMessage(Texts.legacy("&e/kolo slots <id> <liczba> &7- zmień liczbę miejsc"));
        s.sendMessage(Texts.legacy("&e/kolo radius <id> <promień> &7- zmień wielkość koła"));
        s.sendMessage(Texts.legacy("&e/kolo title <id> <tekst|reset> &7- napis nad kołem (kody &)"));
        s.sendMessage(Texts.legacy("&e/kolo info <id>, /kolo list, /kolo delete <id>, /kolo reload"));
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("kolo.admin")) {
            sender.sendMessage(Texts.legacy(plugin.getConfig().getString("messages.no-permission", "&cNie masz uprawnień.")));
            return true;
        }
        if (args.length == 0) {
            help(sender);
            return true;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "help" -> help(sender);
            case "list" -> {
                if (wheels.ids().isEmpty()) say(sender, "Brak kół. Użyj /kolo create <id> <miejsca>.");
                else say(sender, "Koła: &e" + String.join("&f, &e", wheels.ids()));
            }
            case "reload" -> {
                plugin.reloadAll();
                say(sender, "&aPrzeładowano.");
            }
            case "create" -> create(sender, args);
            case "edit", "spin", "here", "slots", "radius", "title", "info", "delete" -> idCommands(sender, sub, args);
            default -> say(sender, "&cNieznana komenda. /kolo help");
        }
        return true;
    }

    private void create(CommandSender sender, String[] args) {
        Player p = needPlayer(sender);
        if (p == null) return;
        if (args.length < 3) {
            say(sender, "&cUżycie: /kolo create <id> <miejsca> [promień]");
            return;
        }
        String id = args[1].toLowerCase(Locale.ROOT);
        if (!id.matches("[a-z0-9_-]{1,32}")) {
            say(sender, "&cId: tylko a-z, 0-9, _ i -, max 32 znaki.");
            return;
        }
        if (wheels.get(id) != null) {
            say(sender, "&cKoło o takim id już istnieje.");
            return;
        }
        int slots;
        try {
            slots = Integer.parseInt(args[2]);
        } catch (NumberFormatException ex) {
            say(sender, "&cLiczba miejsc musi być liczbą.");
            return;
        }
        if (slots < 3 || slots > 40) {
            say(sender, "&cLiczba miejsc: 3-40.");
            return;
        }
        double radius = plugin.getConfig().getDouble("default-radius", 2.5);
        if (args.length >= 4) {
            try {
                radius = Double.parseDouble(args[3].replace(',', '.'));
            } catch (NumberFormatException ex) {
                say(sender, "&cPromień musi być liczbą.");
                return;
            }
        }
        if (radius < 1.0 || radius > 10.0) {
            say(sender, "&cPromień: 1-10 bloków.");
            return;
        }
        wheels.create(id, p, slots, radius);
        say(sender, "&aStworzono koło &e" + id + "&a z " + slots + " miejscami. Dodaj nagrody: &e/kolo edit " + id);
    }

    private void idCommands(CommandSender sender, String sub, String[] args) {
        if (args.length < 2) {
            say(sender, "&cPodaj id koła. /kolo help");
            return;
        }
        Wheel w = wheels.get(args[1]);
        if (w == null) {
            say(sender, "&cNie ma koła o id &e" + args[1]);
            return;
        }
        switch (sub) {
            case "edit" -> {
                Player p = needPlayer(sender);
                if (p == null) return;
                wheels.openEditor(p, w);
                say(sender, "Miejsce 1 = góra koła, kolejne zgodnie z ruchem wskazówek zegara. Zamknij okno, żeby zapisać.");
            }
            case "spin" -> {
                Player p = sender instanceof Player pl ? pl : null;
                if (wheels.startSpin(w, p)) say(sender, "&aKoło się kręci!");
            }
            case "here" -> {
                Player p = needPlayer(sender);
                if (p == null) return;
                wheels.moveHere(w, p);
                say(sender, "&aPrzeniesiono koło.");
            }
            case "slots" -> {
                if (args.length < 3) {
                    say(sender, "&cUżycie: /kolo slots <id> <liczba>");
                    return;
                }
                int n;
                try {
                    n = Integer.parseInt(args[2]);
                } catch (NumberFormatException ex) {
                    say(sender, "&cLiczba miejsc musi być liczbą.");
                    return;
                }
                if (n < 3 || n > 40) {
                    say(sender, "&cLiczba miejsc: 3-40.");
                    return;
                }
                wheels.resize(w, n);
                say(sender, "&aZmieniono liczbę miejsc na " + n + ".");
            }
            case "radius" -> {
                if (args.length < 3) {
                    say(sender, "&cUżycie: /kolo radius <id> <promień>");
                    return;
                }
                double r;
                try {
                    r = Double.parseDouble(args[2].replace(',', '.'));
                } catch (NumberFormatException ex) {
                    say(sender, "&cPromień musi być liczbą.");
                    return;
                }
                if (r < 1.0 || r > 10.0) {
                    say(sender, "&cPromień: 1-10 bloków.");
                    return;
                }
                wheels.setRadius(w, r);
                say(sender, "&aZmieniono promień.");
            }
            case "title" -> {
                if (args.length < 3) {
                    say(sender, "&cUżycie: /kolo title <id> <tekst z kodami &> albo reset");
                    return;
                }
                String text = String.join(" ", Arrays.copyOfRange(args, 2, args.length));
                wheels.setTitle(w, text.equalsIgnoreCase("reset") ? null : text);
                say(sender, "&aZmieniono napis.");
            }
            case "info" -> {
                int filled = 0;
                for (int i = 0; i < w.slots; i++) if (w.items[i] != null) filled++;
                say(sender, "Koło &e" + w.id + "&f: miejsc " + w.slots + ", z nagrodą " + filled
                        + ", promień " + w.radius + ", świat " + w.worldName);
            }
            case "delete" -> {
                wheels.delete(w);
                say(sender, "&aUsunięto koło &e" + w.id + "&a.");
            }
            default -> { }
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission("kolo.admin")) return List.of();
        if (args.length == 1) return filter(SUBS, args[0]);
        String sub = args[0].toLowerCase(Locale.ROOT);
        if (args.length == 2 && NEED_ID.contains(sub)) return filter(new ArrayList<>(wheels.ids()), args[1]);
        if (args.length == 3 && sub.equals("create")) return filter(Arrays.asList("8", "12", "16", "24", "32"), args[2]);
        if (args.length == 3 && sub.equals("slots")) return filter(Arrays.asList("8", "12", "16", "24", "32"), args[2]);
        if (args.length == 3 && sub.equals("title")) return filter(List.of("reset"), args[2]);
        return List.of();
    }

    private List<String> filter(List<String> src, String prefix) {
        String p = prefix.toLowerCase(Locale.ROOT);
        return src.stream().filter(s -> s.toLowerCase(Locale.ROOT).startsWith(p)).collect(Collectors.toList());
    }
}
