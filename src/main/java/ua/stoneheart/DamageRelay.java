package ua.stoneheart;

import org.bukkit.entity.Mob;
import org.bukkit.event.entity.EntityDamageEvent;

/** All damage remains inside Bukkit's normal damage pipeline. No health writes. */
final class DamageRelay {
    private Mob receiving;
    private EntityDamageEvent delivered;

    boolean active() { return receiving != null; }

    void observe(EntityDamageEvent event) {
        if (receiving != null && event.getEntity().equals(receiving)) delivered = event;
    }

    boolean transfer(EntityDamageEvent original, Mob recipient) {
        if (active()) throw new IllegalStateException("Nested graft transfer");
        receiving = recipient;
        delivered = null;
        try {
            // Transfer pre-mitigation damage; only the recipient's defenses apply.
            // Reusing DamageSource preserves damage type and the actual attacker.
            recipient.damage(original.getDamage(), original.getDamageSource());
            // No event is normal for vanilla hurt cooldowns or innate immunity.
            return delivered == null || !delivered.isCancelled();
        } finally {
            receiving = null;
            delivered = null;
        }
    }
}
