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
    private long tick, duration, cooldown, selectionDuration;
    private double range;

    @Override public void onEnable() {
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
                sender.sendMessage("Потрібен дозвіл stoneheart.admin.");
                return true;
            }
            Player target = Bukkit.getPlayerExact(args[1]);
            if (target == null) sender.sendMessage("Гравець має бути онлайн.");
            else giveNeedle(target);
            return true;
        }
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Команда для гравців: /graft [cancel].");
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
        meta.displayName(Component.text("Голка чужої рани", NamedTextColor.LIGHT_PURPLE));
        meta.lore(List.of(Component.text("ПКМ: перший моб → другий моб", NamedTextColor.AQUA),
                Component.text("Шкода першому переходить на другого", NamedTextColor.GRAY),
                Component.text("Після зв’язування бий першого мечем", NamedTextColor.GRAY),
                Component.text("Shift + ПКМ голкою: скасувати", NamedTextColor.GRAY)));
        meta.getPersistentDataContainer().set(needleKey, PersistentDataType.BYTE, (byte) 1);
        needle.setItemMeta(meta);
        if (!player.getInventory().addItem(needle).isEmpty()) {
            SpellVisuals.tell(player, "Звільни місце в інвентарі й повтори команду.");
        } else {
            SpellVisuals.tell(player, "ПКМ голкою по приманці, потім по приймачу. Після цього бий приманку будь-якою зброєю.");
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
            SpellVisuals.tell(player, "Потрібен живий, завантажений і вразливий моб.");
            return false;
        }
        if (mob instanceof Tameable pet && pet.isTamed()) {
            SpellVisuals.tell(player, "Приручені тварини захищені від прищеплення.");
            return false;
        }
        if (participants.containsKey(mob.getUniqueId())) {
            SpellVisuals.tell(player, "Цей моб уже вплетений у зв’язок.");
            return false;
        }
        if (!Graft.near(player.getLocation(), mob.getLocation(), range)) {
            SpellVisuals.tell(player, "Підійди ближче до моба.");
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
            SpellVisuals.tell(player, "Зв’язок уже діє. Бий ПЕРШОГО моба мечем. Shift + ПКМ голкою — розірвати.");
            return;
        }
        long remaining = cooldowns.getOrDefault(owner, 0L) - tick;
        if (remaining > 0) {
            SpellVisuals.tell(player, "Перезарядка: " + (remaining + 19) / 20 + " с.");
            return;
        }
        if (!(event.getRightClicked() instanceof Mob mob)) {
            SpellVisuals.tell(player, "Обери моба. Гравці та стійки для броні не можуть бути цілями.");
            return;
        }
        if (!selectable(player, mob)) return;
        Selection selection = selections.get(owner);
        if (selection == null || tick >= selection.expiresAt()) {
            selections.put(owner, new Selection(mob.getUniqueId(), tick + selectionDuration));
            SpellVisuals.tell(player, "1/2: приманку обрано. Тепер ПКМ по ІНШОМУ мобу — він отримуватиме шкоду.");
            player.playSound(player.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.6f, 1.5f);
            return;
        }
        if (selection.mob().equals(mob.getUniqueId())) {
            SpellVisuals.tell(player, "Це та сама ціль. Обери іншого моба або Shift + ПКМ, щоб скинути вибір.");
            return;
        }
        if (!(Bukkit.getEntity(selection.mob()) instanceof Mob source) || !selectable(player, source)) {
            selections.remove(owner);
            SpellVisuals.tell(player, "Перша ціль недоступна. Почни вибір знову.");
            return;
        }
        if (!Graft.near(source.getLocation(), mob.getLocation(), range)) {
            SpellVisuals.tell(player, "Між двома цілями має бути не більше " + (int) range + " блоків.");
            return;
        }
        Graft graft = new Graft(player, source, mob, tick, duration);
        grafts.put(owner, graft);
        participants.put(source.getUniqueId(), graft);
        participants.put(mob.getUniqueId(), graft);
        selections.remove(owner);
        cooldowns.put(owner, tick + cooldown);
        SpellVisuals.begin(graft);
        SpellVisuals.tell(player, "Чужа рана сплетена на " + duration / 20 + " с. Прибери голку й бий першого моба мечем!");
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
        if (graft != null) end(graft, "Розірвано твоїм жестом.");
        else SpellVisuals.tell(player, "Вибір скинуто. Перезарядка, якщо була, залишається.");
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
            end(graft, "Перенесення заблоковано захистом приймача. Початкова шкода діє звичайно.");
            return;
        }
        event.setCancelled(true);
        double lost = Math.max(0, before - graft.recipient.getHealth() - graft.recipient.getAbsorptionAmount());
        SpellVisuals.impact(graft, lost, tick);
        if (graft.recipient.isDead()) end(graft, "Приймач загинув. Чужа рана завершена.");
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void observeDamage(EntityDamageEvent event) { relay.observe(event); }

    @EventHandler(priority = EventPriority.MONITOR)
    public void death(EntityDeathEvent event) {
        if (relay.active()) return; // Finish recipient death inside transfer before removing state.
        Graft graft = participants.get(event.getEntity().getUniqueId());
        if (graft != null) end(graft, "Одна з цілей загинула.");
    }

    @EventHandler public void quit(PlayerQuitEvent event) {
        UUID owner = event.getPlayer().getUniqueId();
        selections.remove(owner);
        Graft graft = grafts.get(owner);
        if (graft != null) end(graft, "Заклинач вийшов із гри.");
        // Keep cooldown until expiry: reconnecting cannot bypass it.
    }

    private void end(Graft graft, String reason) {
        if (!grafts.remove(graft.owner.getUniqueId(), graft)) return;
        participants.remove(graft.source.getUniqueId(), graft);
        participants.remove(graft.recipient.getUniqueId(), graft);
        SpellVisuals.end(graft);
        if (graft.owner.isOnline()) SpellVisuals.tell(graft.owner, reason);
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
                if (player != null) SpellVisuals.tell(player, "Вибір першої цілі згас. Почни знову.");
                continue;
            }
            SpellVisuals.ring(mob, tick, true);
            player.sendActionBar(Component.text("1/2 ПРИМАНКА → обери іншого моба · "
                    + (entry.getValue().expiresAt() - tick + 19) / 20 + " с", NamedTextColor.AQUA));
        }
        for (Graft graft : List.copyOf(grafts.values())) {
            String reason = graft.ended(tick, range);
            if (reason != null) end(graft, reason);
            else SpellVisuals.pulse(graft, tick);
        }
        for (var entry : cooldowns.entrySet()) {
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player != null && wielding(player) && !grafts.containsKey(entry.getKey())) {
                player.sendActionBar(Component.text("Чужа рана · перезарядка "
                        + (entry.getValue() - tick + 19) / 20 + " с", NamedTextColor.GRAY));
            }
        }
    }
}
