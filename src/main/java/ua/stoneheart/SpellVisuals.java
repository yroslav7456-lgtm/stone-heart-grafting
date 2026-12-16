package ua.stoneheart;

import java.util.Locale;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

final class SpellVisuals {
    private static final Particle.DustOptions CYAN = dust(65, 225, 220, 0.8f);
    private static final Particle.DustOptions RED = dust(235, 50, 90, 0.8f);
    private static final Particle.DustOptions WHITE = dust(255, 230, 240, 1.3f);

    private static Particle.DustOptions dust(int r, int g, int b, float size) {
        return new Particle.DustOptions(Color.fromRGB(r, g, b), size);
    }

    static String hearts(double health) { return String.format(Locale.ROOT, "%.1f", health / 2); }

    static void ring(Mob mob, long tick, boolean source) {
        Location base = mob.getLocation().add(0, 0.15, 0);
        double radius = Math.max(0.45, mob.getWidth() * 0.7);
        for (int i = 0; i < 8; i++) {
            double angle = i * Math.PI / 4 + tick * 0.03;
            base.getWorld().spawnParticle(Particle.DUST,
                    base.clone().add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius),
                    1, 0, 0, 0, 0, source ? CYAN : RED);
        }
    }

    static Location center(Mob mob) { return mob.getLocation().add(0, mob.getHeight() * 0.6, 0); }

    static void begin(Graft graft) {
        graft.bar = BossBar.bossBar(Component.text("Чужа рана", NamedTextColor.LIGHT_PURPLE),
                1f, BossBar.Color.PURPLE, BossBar.Overlay.PROGRESS);
        graft.owner.showBossBar(graft.bar);
        graft.owner.playSound(graft.owner.getLocation(), Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 0.6f, 1.5f);
    }

    static void pulse(Graft graft, long tick) {
        ring(graft.source, tick, true);
        ring(graft.recipient, tick, false);
        Location start = center(graft.source);
        Vector delta = center(graft.recipient).toVector().subtract(start.toVector());
        int steps = Math.max(1, Math.min(32, (int) Math.ceil(delta.length() * 2)));
        for (int i = 0; i <= steps; i++) {
            start.getWorld().spawnParticle(Particle.DUST,
                    start.clone().add(delta.clone().multiply((double) i / steps)),
                    1, 0, 0, 0, 0, i < steps / 2 ? CYAN : RED);
        }
        // A moving spark reveals the direction even before the first hit.
        double phase = (tick % 20) / 20.0;
        start.getWorld().spawnParticle(Particle.DUST, start.clone().add(delta.clone().multiply(phase)),
                2, 0.03, 0.03, 0.03, 0, WHITE);
        if (tick - graft.lastTransfer < 12) {
            double impactPhase = Math.min(1, (tick - graft.lastTransfer) / 10.0);
            start.getWorld().spawnParticle(Particle.ELECTRIC_SPARK,
                    start.clone().add(delta.clone().multiply(impactPhase)), 3, 0.08, 0.08, 0.08, 0.01);
        }
        long remaining = (graft.expiresAt - tick + 19) / 20;
        graft.bar.name(Component.text("Чужа рана · " + remaining + " с · перенесено "
                + hearts(graft.transferred) + " ♥", NamedTextColor.LIGHT_PURPLE));
        graft.bar.progress(Math.clamp((float) (graft.expiresAt - tick) / (graft.expiresAt - graft.startedAt), 0f, 1f));
        graft.owner.sendActionBar(Component.text("ПРИМАНКА " + hearts(graft.source.getHealth()) + " ♥", NamedTextColor.AQUA)
                .append(Component.text("  →  ", NamedTextColor.WHITE))
                .append(Component.text("ПРИЙМАЧ " + hearts(graft.recipient.getHealth()) + " ♥", NamedTextColor.RED))
                .append(Component.text(" · бий першого будь-якою зброєю", NamedTextColor.GRAY)));
    }

    static void impact(Graft graft, double actualDamage, long tick) {
        graft.lastTransfer = tick;
        graft.transferred += actualDamage;
        graft.source.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, center(graft.source), 5, 0.2, 0.3, 0.2, 0.02);
        if (actualDamage > 0) {
            graft.recipient.getWorld().spawnParticle(Particle.DAMAGE_INDICATOR, center(graft.recipient), 4, 0.2, 0.3, 0.2, 0.01);
            graft.owner.playSound(center(graft.recipient), Sound.BLOCK_AMETHYST_BLOCK_HIT, 0.5f, 0.7f);
        }
    }

    static void end(Graft graft) {
        if (graft.bar != null) graft.owner.hideBossBar(graft.bar);
        if (graft.owner.isOnline()) graft.owner.playSound(graft.owner.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_BREAK, 0.4f, 1.6f);
    }

    static void tell(Player player, String text) {
        player.sendMessage(Component.text("[Чужа рана] ", NamedTextColor.LIGHT_PURPLE)
                .append(Component.text(text, NamedTextColor.GRAY)));
    }
}
