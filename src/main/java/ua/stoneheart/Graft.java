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
        if (!owner.isOnline()) return "end.offline";
        if (owner.isDead()) return "end.caster-death";
        if (!owner.hasPermission("stoneheart.use")) return "end.permission";
        if (tick >= expiresAt) return "end.expired";
        if (source.isDead() || recipient.isDead()) return "end.death";
        if (!source.isValid() || !recipient.isValid()) return "end.unavailable";
        if (source.isInvulnerable() || recipient.isInvulnerable()) return "end.invulnerable";
        if (!near(owner.getLocation(), source.getLocation(), range)
                || !near(owner.getLocation(), recipient.getLocation(), range)
                || !near(source.getLocation(), recipient.getLocation(), range)) {
            return "end.range";
        }
        return null;
    }

    static boolean near(Location a, Location b, double distance) {
        return a.getWorld().equals(b.getWorld()) && a.distanceSquared(b) <= distance * distance;
    }
}
