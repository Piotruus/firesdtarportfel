package pl.firestar.portfel;

import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class FirestarPortfel extends JavaPlugin {
    private static FirestarPortfel instance;
    private WalletManager wallet;
    private ShopManager shop;
    private DailyReward daily;
    private MenuManager menus;

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();

        wallet = new WalletManager(this);
        wallet.load();
        shop = new ShopManager(this);
        shop.load();
        daily = new DailyReward(this);
        menus = new MenuManager(this);
        getServer().getPluginManager().registerEvents(menus, this);

        bind("portfel", new PortfelCommand(this));
        bind("vpln", new VplnCommand(this));

        if (getServer().getPluginManager().getPlugin("PlaceholderAPI") != null) {
            new VplnExpansion(this).register();
            getLogger().info("Zarejestrowano placeholdery PlaceholderAPI (%vpln_...%).");
        }

        long period = Math.max(1, getConfig().getLong("settings.autosave-minutes", 3)) * 60L * 20L;
        getServer().getScheduler().runTaskTimerAsynchronously(this, () -> wallet.saveIfDirty(), period, period);

        // gracze online po /reload
        for (Player p : getServer().getOnlinePlayers()) wallet.touch(p);
    }

    @Override
    public void onDisable() {
        if (wallet != null) wallet.saveNow();
    }

    private void bind(String name, TabExecutor handler) {
        PluginCommand c = getCommand(name);
        if (c == null) return;
        c.setExecutor(handler);
        c.setTabCompleter(handler);
    }

    public void reloadAll() {
        reloadConfig();
        shop.load();
    }

    public static FirestarPortfel get() { return instance; }
    public WalletManager wallet() { return wallet; }
    public ShopManager shop() { return shop; }
    public DailyReward daily() { return daily; }
    public MenuManager menus() { return menus; }

    public String currency() {
        return getConfig().getString("currency.name", "vPLN");
    }

    // ---------------- wiadomosci ----------------

    public String m(String key, String... kv) {
        String s = getConfig().getString("messages." + key, "&cBrak wiadomosci: " + key);
        return fill(s, kv);
    }

    private String fill(String s, String... kv) {
        s = s.replace("%prefix%", getConfig().getString("messages.prefix", ""));
        s = s.replace("%currency%", currency());
        for (int i = 0; i + 1 < kv.length; i += 2) s = s.replace(kv[i], kv[i + 1]);
        return s;
    }

    public void send(CommandSender to, String key, String... kv) {
        to.sendMessage(Text.c(m(key, kv)));
    }

    public void sendList(CommandSender to, String key, String... kv) {
        for (String line : getConfig().getStringList("messages." + key)) {
            to.sendMessage(Text.c(fill(line, kv)));
        }
    }

    public void sendTop(CommandSender to) {
        List<Map.Entry<UUID, Long>> top = wallet.top(getConfig().getInt("settings.top-size", 10));
        to.sendMessage(Text.c(m("top-header")));
        if (top.isEmpty()) {
            send(to, "top-empty");
            return;
        }
        int i = 1;
        for (Map.Entry<UUID, Long> e : top) {
            to.sendMessage(Text.c(m("top-line",
                    "%pos%", String.valueOf(i++),
                    "%player%", wallet.nameOf(e.getKey()),
                    "%balance%", Money.fmt(e.getValue()))));
        }
    }

    public void sound(Player p, String key) {
        String v = getConfig().getString("sounds." + key, "");
        if (v == null || v.isBlank()) return;
        String[] a = v.split(";");
        float vol = 1f, pitch = 1f;
        try {
            if (a.length > 1) vol = Float.parseFloat(a[1].trim());
            if (a.length > 2) pitch = Float.parseFloat(a[2].trim());
        } catch (NumberFormatException ignored) {
        }
        p.playSound(p.getLocation(), a[0].trim(), vol, pitch);
    }
}
