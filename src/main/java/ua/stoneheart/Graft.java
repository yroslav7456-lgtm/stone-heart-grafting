package ua.stoneheart;

import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.Location;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;

/** Disjoint directed edge: incoming damage to source is offered to recipient. */
final class Graft {
    final Player owner;
    final Mob source;
    final Mob recipient;
    final long startedAt;
    final long expiresAt;
    BossBar bar;
    long lastTransfer = -100;
    double transferred;

    Graft(Player owner, Mob source, Mob recipient, long startedAt, long duration) {
        this.owner = owner;
        this.source = source;
        this.recipient = recipient;
        this.startedAt = startedAt;
        this.expiresAt = startedAt + duration;
    }

    String ended(long tick, double range) {
        if (!owner.isOnline()) return "Ти вийшов із гри.";
        if (owner.isDead()) return "Заклинач загинув.";
        if (!owner.hasPermission("stoneheart.use")) return "Немає дозволу на заклинання.";
        if (tick >= expiresAt) return "Час заклинання вичерпано.";
        if (source.isDead() || recipient.isDead()) return "Одна з цілей загинула.";
        if (!source.isValid() || !recipient.isValid()) return "Одна з цілей більше недоступна.";
        if (source.isInvulnerable() || recipient.isInvulnerable()) return "Одна з цілей стала невразливою.";
        if (!near(owner.getLocation(), source.getLocation(), range)
                || !near(owner.getLocation(), recipient.getLocation(), range)
                || !near(source.getLocation(), recipient.getLocation(), range)) {
            return "Цілі розділив світ або відстань понад " + (int) range + " блоки.";
        }
        return null;
    }

    static boolean near(Location a, Location b, double distance) {
        return a.getWorld().equals(b.getWorld()) && a.distanceSquared(b) <= distance * distance;
    }
}
