package ua.stoneheart;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ProxiedCommandSender;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Tameable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

public final class StoneHeartPlugin extends JavaPlugin implements Listener {
    private record Selection(UUID mob, long expiresAt) {}
    private final Map<UUID, Selection> selections = new HashMap<>();
    private final Map<UUID, Graft> grafts = new HashMap<>();
    private final Map<UUID, Graft> participants = new HashMap<>();
    private final Map<UUID, Long> cooldowns = new HashMap<>();
    private final DamageRelay relay = new DamageRelay();
    private NamespacedKey needleKey;
    private Messages text;
    private long tick, duration, cooldown, selectionDuration;
    private double range;

    @Override public void onEnable() {
        text = new Messages();
        saveDefaultConfig();
        duration = seconds("duration-seconds", 15);
        cooldown = seconds("cooldown-seconds", 20);
        selectionDuration = seconds("selection-seconds", 15);
        double configuredRange = getConfig().getDouble("max-distance", 24);
        range = Double.isFinite(configuredRange) ? Math.clamp(configuredRange, 4, 64) : 24;
        needleKey = new NamespacedKey(this, "needle");
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getScheduler().runTaskTimer(this, this::pulse, 1, 1);
    }

    private long seconds(String key, int fallback) {
        return Math.clamp(getConfig().getLong(key, fallback), 1, 3600) * 20;
    }

    @Override public void onDisable() {
        getServer().getScheduler().cancelTasks(this);
        for (Graft graft : grafts.values()) SpellVisuals.end(graft);
        selections.clear();
        grafts.clear();
        participants.clear();
        cooldowns.clear();
    }

    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (sender instanceof ProxiedCommandSender proxy) sender = proxy.getCallee();
        if (args.length == 2 && args[0].equalsIgnoreCase("give")) {
            if (!sender.hasPermission("stoneheart.admin")) {
                sender.sendMessage(text.get("error.admin"));
                return true;
            }
            Player target = Bukkit.getPlayerExact(args[1]);
            if (target == null) sender.sendMessage(text.get("error.offline"));
            else giveNeedle(target);
            return true;
        }
        if (!(sender instanceof Player player)) {
            sender.sendMessage(text.get("error.player"));
            return true;
        }
        if (!player.hasPermission("stoneheart.use")) return true;
        if (args.length == 1 && args[0].equalsIgnoreCase("cancel")) {
            cancel(player);
            return true;
        }
        if (args.length != 0) return false;
        giveNeedle(player);
        return true;
    }

    private void giveNeedle(Player player) {
        ItemStack needle = new ItemStack(Material.STICK);
        var meta = needle.getItemMeta();
        meta.displayName(Component.text(text.get("needle.name"), NamedTextColor.LIGHT_PURPLE));
        meta.lore(List.of(Component.text(text.get("needle.lore1"), NamedTextColor.AQUA),
                Component.text(text.get("needle.lore2"), NamedTextColor.GRAY),
                Component.text(text.get("needle.lore3"), NamedTextColor.GRAY),
                Component.text(text.get("needle.lore4"), NamedTextColor.GRAY)));
        meta.getPersistentDataContainer().set(needleKey, PersistentDataType.BYTE, (byte) 1);
        needle.setItemMeta(meta);
        if (!player.getInventory().addItem(needle).isEmpty()) {
            text.tell(player, "error.inventory");
        } else {
            text.tell(player, "help.needle");
        }
    }

    private boolean wielding(Player player) {
        ItemStack item = player.getInventory().getItemInMainHand();
        return player.hasPermission("stoneheart.use") && player.getGameMode() != GameMode.SPECTATOR
                && item.getType() == Material.STICK && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(needleKey, PersistentDataType.BYTE);
    }

    private boolean selectable(Player player, Mob mob) {
        if (!mob.isValid() || mob.isDead() || mob.isInvulnerable()) {
            text.tell(player, "error.vulnerable");
            return false;
        }
        if (mob instanceof Tameable pet && pet.isTamed()) {
            text.tell(player, "error.pet");
            return false;
        }
        if (participants.containsKey(mob.getUniqueId())) {
            text.tell(player, "error.busy");
            return false;
        }
        if (!Graft.near(player.getLocation(), mob.getLocation(), range)) {
            text.tell(player, "error.near");
            return false;
        }
        return true;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void selectMob(PlayerInteractEntityEvent event) {
        Player player = event.getPlayer();
        if (event.getHand() != EquipmentSlot.HAND || !wielding(player)) return;
        event.setCancelled(true);
        if (player.isSneaking()) { cancel(player); return; }
        UUID owner = player.getUniqueId();
        if (grafts.containsKey(owner)) {
            text.tell(player, "help.active");
            return;
        }
        long remaining = cooldowns.getOrDefault(owner, 0L) - tick;
        if (remaining > 0) {
            text.tell(player, "cooldown.chat", (remaining + 19) / 20);
            return;
        }
        if (!(event.getRightClicked() instanceof Mob mob)) {
            text.tell(player, "error.mob");
            return;
        }
        if (!selectable(player, mob)) return;
        Selection selection = selections.get(owner);
        if (selection == null || tick >= selection.expiresAt()) {
            selections.put(owner, new Selection(mob.getUniqueId(), tick + selectionDuration));
            text.tell(player, "select.first");
            player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.6f, 1.5f);
            return;
        }
        if (selection.mob().equals(mob.getUniqueId())) {
            text.tell(player, "error.same");
            return;
        }
        if (!(Bukkit.getEntity(selection.mob()) instanceof Mob source) || !selectable(player, source)) {
            selections.remove(owner);
            text.tell(player, "error.first");
            return;
        }
        if (!Graft.near(source.getLocation(), mob.getLocation(), range)) {
            text.tell(player, "error.range", (int) range);
            return;
        }
        Graft graft = new Graft(player, source, mob, tick, duration);
        grafts.put(owner, graft);
        participants.put(source.getUniqueId(), graft);
        participants.put(mob.getUniqueId(), graft);
        selections.remove(owner);
        cooldowns.put(owner, tick + cooldown);
        SpellVisuals.begin(graft, text);
        text.tell(player, "cast.success", duration / 20);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void interact(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || !wielding(event.getPlayer())) return;
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        // Air use may be pre-cancelled by vanilla, but must still allow the cancel gesture.
        if (event.getPlayer().isSneaking()) {
            event.setCancelled(true);
            cancel(event.getPlayer());
        }
    }

    private void cancel(Player player) {
        selections.remove(player.getUniqueId());
        Graft graft = grafts.get(player.getUniqueId());
        if (graft != null) end(graft, "end.cancel");
        else text.tell(player, "select.reset");
        player.sendActionBar(Component.empty());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void damage(EntityDamageEvent event) {
        if (relay.active() || event.getDamage() <= 0 || !Double.isFinite(event.getDamage())) return;
        if (event.getCause() == EntityDamageEvent.DamageCause.KILL
                || event.getCause() == EntityDamageEvent.DamageCause.VOID
                || event.getCause() == EntityDamageEvent.DamageCause.SUICIDE) return;
        Graft graft = participants.get(event.getEntity().getUniqueId());
        if (graft == null || !event.getEntity().equals(graft.source)) return;
        String reason = graft.ended(tick, range);
        if (reason != null) { end(graft, reason); return; }
        double before = graft.recipient.getHealth() + graft.recipient.getAbsorptionAmount();
        boolean accepted = relay.transfer(event, graft.recipient);
        if (!accepted) {
            end(graft, "end.blocked");
            return;
        }
        event.setCancelled(true);
        double lost = Math.max(0, before - graft.recipient.getHealth() - graft.recipient.getAbsorptionAmount());
        SpellVisuals.impact(graft, lost, tick);
        if (graft.recipient.isDead()) end(graft, "end.recipient-death");
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void observeDamage(EntityDamageEvent event) { relay.observe(event); }

    @EventHandler(priority = EventPriority.MONITOR)
    public void death(EntityDeathEvent event) {
        if (relay.active()) return; // Finish recipient death inside transfer before removing state.
        Graft graft = participants.get(event.getEntity().getUniqueId());
        if (graft != null) end(graft, "end.death");
    }

    @EventHandler public void quit(PlayerQuitEvent event) {
        UUID owner = event.getPlayer().getUniqueId();
        selections.remove(owner);
        Graft graft = grafts.get(owner);
        if (graft != null) end(graft, "end.quit");
        // Keep cooldown until expiry: reconnecting cannot bypass it.
    }

    private void end(Graft graft, String reason) {
        if (!grafts.remove(graft.owner.getUniqueId(), graft)) return;
        participants.remove(graft.source.getUniqueId(), graft);
        participants.remove(graft.recipient.getUniqueId(), graft);
        SpellVisuals.end(graft);
        if (graft.owner.isOnline()) text.tell(graft.owner, reason, (int) range);
    }

    private void pulse() {
        tick++;
        if (tick % 5 != 0) return;
        cooldowns.entrySet().removeIf(entry -> tick >= entry.getValue());
        var selectionIterator = selections.entrySet().iterator();
        while (selectionIterator.hasNext()) {
            var entry = selectionIterator.next();
            Player player = Bukkit.getPlayer(entry.getKey());
            var selected = Bukkit.getEntity(entry.getValue().mob());
            if (player == null || !player.hasPermission("stoneheart.use") || player.isDead()
                    || tick >= entry.getValue().expiresAt() || !(selected instanceof Mob mob)
                    || !mob.isValid() || mob.isDead() || !Graft.near(player.getLocation(), mob.getLocation(), range)) {
                selectionIterator.remove();
                if (player != null) text.tell(player, "select.expired");
                continue;
            }
            SpellVisuals.ring(mob, tick, true);
            player.sendActionBar(Component.text(text.get("select.hud", (entry.getValue().expiresAt() - tick + 19) / 20), NamedTextColor.AQUA));
        }
        for (Graft graft : List.copyOf(grafts.values())) {
            String reason = graft.ended(tick, range);
            if (reason != null) end(graft, reason);
            else SpellVisuals.pulse(graft, tick, text);
        }
        for (var entry : cooldowns.entrySet()) {
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player != null && wielding(player) && !grafts.containsKey(entry.getKey())) {
                player.sendActionBar(Component.text(text.get("cooldown.hud", (entry.getValue() - tick + 19) / 20), NamedTextColor.GRAY));
            }
        }
    }
}
