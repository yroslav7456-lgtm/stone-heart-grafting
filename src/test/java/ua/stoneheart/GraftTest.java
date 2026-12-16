package ua.stoneheart;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class GraftTest {
    World world;
    Mob source, recipient;
    Player owner;
    Graft graft;

    @BeforeEach void setup() {
        world = mock(World.class);
        source = mock(Mob.class);
        recipient = mock(Mob.class);
        owner = mock(Player.class);
        when(owner.isOnline()).thenReturn(true);
        when(owner.hasPermission("stoneheart.use")).thenReturn(true);
        when(owner.getLocation()).thenReturn(new Location(world, 0, 64, 0));
        when(source.isValid()).thenReturn(true);
        when(recipient.isValid()).thenReturn(true);
        when(source.getLocation()).thenReturn(new Location(world, 2, 64, 0));
        when(recipient.getLocation()).thenReturn(new Location(world, 5, 64, 0));
        graft = new Graft(owner, source, recipient, 0, 300);
    }

    @Test void expiryBoundary() {
        assertNull(graft.ended(299, 24));
        assertNotNull(graft.ended(300, 24));
    }

    @Test void deadOrUnloadedEndpointBreaksLink() {
        when(recipient.isDead()).thenReturn(true);
        assertNotNull(graft.ended(1, 24));
        when(recipient.isDead()).thenReturn(false);
        when(source.isValid()).thenReturn(false);
        assertNotNull(graft.ended(1, 24));
    }

    @Test void checksAllThreeDistances() {
        when(source.getLocation()).thenReturn(new Location(world, -20, 64, 0));
        when(recipient.getLocation()).thenReturn(new Location(world, 20, 64, 0));
        assertNotNull(graft.ended(1, 24));
        when(source.getLocation()).thenReturn(new Location(world, 0, 64, 0));
        assertNull(graft.ended(1, 24));
        when(owner.getLocation()).thenReturn(new Location(world, -30, 64, 0));
        assertNotNull(graft.ended(1, 24));
    }

    @Test void worldChangeAndInvulnerabilityBreakLink() {
        when(recipient.getLocation()).thenReturn(new Location(mock(World.class), 5, 64, 0));
        assertNotNull(graft.ended(1, 24));
        when(recipient.getLocation()).thenReturn(new Location(world, 5, 64, 0));
        when(recipient.isInvulnerable()).thenReturn(true);
        assertNotNull(graft.ended(1, 24));
    }

    @Test void logoutDeathAndPermissionLossBreakLink() {
        when(owner.isOnline()).thenReturn(false);
        assertNotNull(graft.ended(1, 24));
        when(owner.isOnline()).thenReturn(true);
        when(owner.isDead()).thenReturn(true);
        assertNotNull(graft.ended(1, 24));
        when(owner.isDead()).thenReturn(false);
        when(owner.hasPermission("stoneheart.use")).thenReturn(false);
        assertNotNull(graft.ended(1, 24));
    }
}
