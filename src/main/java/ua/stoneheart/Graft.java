package ua.stoneheart;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;

/** A temporary rule connecting one loaded block to one living mob. */
final class Graft {
    final Mob mob;
    final Location anchor;
    private final Material originalType;
    private final long expiresAt;
    private long nextHit;

    Graft(Mob mob, Block block, long expiresAt) {
        this.mob = mob;
        this.anchor = block.getLocation().add(0.5, 0.5, 0.5);
        this.originalType = block.getType();
        this.expiresAt = expiresAt;
    }

    boolean matches(Block block) {
        return anchor.getWorld().equals(block.getWorld())
                && anchor.getBlockX() == block.getX()
                && anchor.getBlockY() == block.getY()
                && anchor.getBlockZ() == block.getZ();
    }

    boolean valid(Player owner, long tick, double maxDistance) {
        // Check loading before getBlock(), so the spell never loads chunks.
        return tick < expiresAt && owner.isOnline() && !owner.isDead()
                && mob.isValid() && !mob.isDead()
                && anchor.getWorld().isChunkLoaded(anchor.getBlockX() >> 4, anchor.getBlockZ() >> 4)
                && anchor.getBlock().getType() == originalType
                && near(anchor, owner.getLocation(), maxDistance)
                && near(anchor, mob.getLocation(), maxDistance)
                && near(owner.getLocation(), mob.getLocation(), maxDistance);
    }

    boolean takeHit(long tick, long interval) {
        if (tick < nextHit) return false;
        nextHit = tick + interval;
        return true;
    }

    static boolean near(Location a, Location b, double distance) {
        return a.getWorld().equals(b.getWorld()) && a.distanceSquared(b) <= distance * distance;
    }
}
