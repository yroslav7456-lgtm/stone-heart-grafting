package ua.stoneheart;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;

public final class StoneHeartPlugin extends JavaPlugin implements Listener {
    private record Selection(UUID mob, long expiresAt) {}
    private final Map<UUID, Selection> selections = new HashMap<>();
    private final Map<UUID, Graft> grafts = new HashMap<>();
    private final Map<UUID, Long> cooldowns = new HashMap<>();
    private final Particle.DustOptions thread = new Particle.DustOptions(Color.fromRGB(185, 45, 90), 0.8f);
    private NamespacedKey needleKey;
    private long tick;
    private long duration, cooldown, selectionDuration, hitInterval;
    private double damage, range;

    @Override public void onEnable() {
        saveDefaultConfig();
        duration = seconds("duration-seconds", 15);
        cooldown = seconds("cooldown-seconds", 30);
        selectionDuration = seconds("selection-seconds", 15);
        hitInterval = Math.clamp(getConfig().getLong("hit-interval-ticks", 10), 10, 1200);
        damage = bounded("damage", 4, 0.1, 100);
        range = bounded("max-distance", 24, 2, 64);
        needleKey = new NamespacedKey(this, "needle");
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getScheduler().runTaskTimer(this, this::pulse, 1, 1);
    }

    private long seconds(String key, int fallback) {
        return Math.clamp(getConfig().getLong(key, fallback), 1, 3600) * 20;
    }

    private double bounded(String key, double fallback, double min, double max) {
        double value = getConfig().getDouble(key, fallback);
        return Double.isFinite(value) ? Math.clamp(value, min, max) : fallback;
    }

    @Override public void onDisable() {
        getServer().getScheduler().cancelTasks(this);
        selections.clear();
        grafts.clear();
        cooldowns.clear();
    }

    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Ця команда доступна лише гравцям.");
            return true;
        }
        if (!player.hasPermission("stoneheart.use")) return true;
        if (args.length == 1 && args[0].equalsIgnoreCase("cancel")) {
            selections.remove(player.getUniqueId());
            grafts.remove(player.getUniqueId());
            tell(player, "Прищеплення скасовано. Перезарядка залишається.");
            return true;
        }
        if (args.length != 0) return false;
        ItemStack needle = new ItemStack(Material.STICK);
        var meta = needle.getItemMeta();
        meta.displayName(Component.text("Голка прищеплення", NamedTextColor.LIGHT_PURPLE));
        meta.lore(List.of(Component.text("ПКМ: моб → блок", NamedTextColor.GRAY),
                Component.text("ЛКМ по блоку: поранити моба", NamedTextColor.GRAY),
                Component.text("Shift + ПКМ: скасувати", NamedTextColor.GRAY)));
        meta.getPersistentDataContainer().set(needleKey, PersistentDataType.BYTE, (byte) 1);
        needle.setItemMeta(meta);
        if (!player.getInventory().addItem(needle).isEmpty()) {
            tell(player, "Звільни місце в інвентарі й повтори команду.");
        } else {
            tell(player, "Обери моба правою кнопкою, потім — твердий блок.");
        }
        return true;
    }

    private boolean wielding(Player player) {
        ItemStack item = player.getInventory().getItemInMainHand();
        return player.hasPermission("stoneheart.use") && player.getGameMode() != GameMode.SPECTATOR
                && item.getType() == Material.STICK && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(needleKey, PersistentDataType.BYTE);
    }

    private boolean ready(Player player) {
        UUID id = player.getUniqueId();
        if (grafts.containsKey(id)) {
            tell(player, "Зв’язок уже існує. Shift + ПКМ, щоб розірвати його.");
            return false;
        }
        long remaining = cooldowns.getOrDefault(id, 0L) - tick;
        if (remaining > 0) {
            tell(player, "Перезарядка: " + (remaining + 19) / 20 + " с.");
            return false;
        }
        return true;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void selectMob(PlayerInteractEntityEvent event) {
        Player player = event.getPlayer();
        if (event.getHand() != EquipmentSlot.HAND || !wielding(player)) return;
        event.setCancelled(true);
        if (cancelGesture(player) || !ready(player)) return;
        if (!(event.getRightClicked() instanceof Mob mob) || !mob.isValid() || mob.isDead()) {
            tell(player, "Обери живого моба. Гравців і стійки для броні прищепити не можна.");
            return;
        }
        if (!Graft.near(player.getLocation(), mob.getLocation(), range)) return;
        selections.put(player.getUniqueId(), new Selection(mob.getUniqueId(), tick + selectionDuration));
        tell(player, "Моба обрано. Тепер натисни ПКМ по твердому блоку.");
        player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.7f, 1.4f);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void interact(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        if (event.getHand() != EquipmentSlot.HAND || !wielding(player)) return;
        Action action = event.getAction();
        if (action == Action.LEFT_CLICK_BLOCK) {
            // Respect an earlier protection plugin's decision about the block.
            if (event.useInteractedBlock() != org.bukkit.event.Event.Result.DENY) hit(event);
            return;
        }
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) return;
        // Air interactions can be pre-cancelled by vanilla; cancellation must still work.
        if (action == Action.RIGHT_CLICK_BLOCK
                && event.useInteractedBlock() == org.bukkit.event.Event.Result.DENY) return;
        event.setCancelled(true);
        if (cancelGesture(player) || action == Action.RIGHT_CLICK_AIR || !ready(player)) return;
        Selection selected = selections.get(player.getUniqueId());
        if (selected == null || tick >= selected.expiresAt()) {
            selections.remove(player.getUniqueId());
            tell(player, "Спочатку обери моба правою кнопкою.");
            return;
        }
        Block block = event.getClickedBlock();
        if (block == null || !block.getType().isSolid() || block.getType().getHardness() < 0) {
            tell(player, "Потрібен твердий блок, який можна зламати.");
            return;
        }
        if (!(Bukkit.getEntity(selected.mob()) instanceof Mob mob)) {
            selections.remove(player.getUniqueId());
            tell(player, "Обраний моб більше недоступний.");
            return;
        }
        Graft graft = new Graft(mob, block, tick + duration);
        if (!graft.valid(player, tick, range)) {
            tell(player, "Підійди ближче: моб і блок мають бути поруч у тому самому світі.");
            return;
        }
        grafts.put(player.getUniqueId(), graft);
        selections.remove(player.getUniqueId());
        cooldowns.put(player.getUniqueId(), tick + cooldown);
        tell(player, "Камінь отримав серце. Бий блок голкою! Зв’язок: " + duration / 20 + " с.");
        player.playSound(graft.anchor, Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 0.7f, 1.5f);
    }

    private boolean cancelGesture(Player player) {
        if (!player.isSneaking()) return false;
        selections.remove(player.getUniqueId());
        grafts.remove(player.getUniqueId());
        tell(player, "Зв’язок розірвано. Перезарядка залишається.");
        return true;
    }

    private void hit(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        Graft graft = grafts.get(player.getUniqueId());
        if (graft == null || !graft.matches(event.getClickedBlock())) return;
        event.setCancelled(true); // The needle attacks the concept, preserving the block.
        if (!graft.valid(player, tick, range)) {
            grafts.remove(player.getUniqueId());
            tell(player, "Зв’язок згас.");
            return;
        }
        if (!graft.takeHit(tick, hitInterval)) return;
        // Normal attributed damage: armor, invulnerability frames and damage events still apply.
        graft.mob.damage(damage, player);
        player.getWorld().spawnParticle(Particle.HEART, graft.anchor.clone().add(0, 0.6, 0), 2, 0.15, 0.15, 0.15);
        player.playSound(graft.anchor, Sound.BLOCK_AMETHYST_BLOCK_HIT, 0.8f, 0.7f);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void preventCreativeBreak(BlockBreakEvent event) {
        // Creative mode can attempt instant breaking even when left-click was cancelled.
        Graft graft = grafts.get(event.getPlayer().getUniqueId());
        if (graft != null && wielding(event.getPlayer()) && graft.matches(event.getBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler public void quit(PlayerQuitEvent event) {
        selections.remove(event.getPlayer().getUniqueId());
        grafts.remove(event.getPlayer().getUniqueId());
        // Keep the cooldown until expiry, so reconnecting cannot bypass it.
    }

    private void pulse() {
        tick++;
        if (tick % 5 != 0) return;
        selections.entrySet().removeIf(entry -> tick >= entry.getValue().expiresAt());
        cooldowns.entrySet().removeIf(entry -> tick >= entry.getValue());
        var iterator = grafts.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            Player player = Bukkit.getPlayer(entry.getKey());
            Graft graft = entry.getValue();
            if (player == null || !player.hasPermission("stoneheart.use") || !graft.valid(player, tick, range)) {
                iterator.remove();
                if (player != null) tell(player, "Зв’язок згас.");
                continue;
            }
            Location end = graft.mob.getLocation().add(0, graft.mob.getHeight() * 0.5, 0);
            Vector delta = end.toVector().subtract(graft.anchor.toVector());
            int steps = Math.max(1, Math.min(48, (int) Math.ceil(delta.length() * 2)));
            for (int i = 0; i <= steps; i++) {
                Location point = graft.anchor.clone().add(delta.clone().multiply((double) i / steps));
                player.getWorld().spawnParticle(Particle.DUST, point, 1, 0, 0, 0, 0, thread);
            }
        }
    }

    private void tell(Player player, String text) {
        player.sendMessage(Component.text("[Камінь із серцем] ", NamedTextColor.LIGHT_PURPLE)
                .append(Component.text(text, NamedTextColor.GRAY)));
    }
}
