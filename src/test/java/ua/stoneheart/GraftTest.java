package ua.stoneheart;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class GraftTest {
    World world;
    Block block;
    Mob mob;
    Player owner;
    Graft graft;

    @BeforeEach void setup() {
        world = mock(World.class);
        block = mock(Block.class);
        mob = mock(Mob.class);
        owner = mock(Player.class);
        when(block.getWorld()).thenReturn(world);
        when(block.getLocation()).thenAnswer(ignored -> new Location(world, 0, 64, 0));
        when(block.getType()).thenReturn(Material.STONE);
        when(block.getY()).thenReturn(64);
        when(world.isChunkLoaded(0, 0)).thenReturn(true);
        when(world.getBlockAt(anyInt(), anyInt(), anyInt())).thenReturn(block);
        when(world.getBlockAt(any(Location.class))).thenReturn(block);
        when(mob.isValid()).thenReturn(true);
        when(mob.getLocation()).thenReturn(new Location(world, 3, 64, 0));
        when(owner.isOnline()).thenReturn(true);
        when(owner.getLocation()).thenReturn(new Location(world, 1, 64, 0));
        graft = new Graft(mob, block, 300);
    }

    @Test void expiresAtBoundary() {
        assertTrue(graft.valid(owner, 299, 24));
        assertFalse(graft.valid(owner, 300, 24));
    }

    @Test void hitIntervalCannotBeBypassedByClickSpam() {
        assertTrue(graft.takeHit(1, 10));
        assertFalse(graft.takeHit(1, 10));
        assertFalse(graft.takeHit(10, 10));
        assertTrue(graft.takeHit(11, 10));
    }

    @Test void deadOrUnloadedMobBreaksLink() {
        when(mob.isDead()).thenReturn(true);
        assertFalse(graft.valid(owner, 1, 24));
        when(mob.isDead()).thenReturn(false);
        when(mob.isValid()).thenReturn(false);
        assertFalse(graft.valid(owner, 1, 24));
    }

    @Test void unloadedAnchorNeverLoadsChunk() {
        when(world.isChunkLoaded(0, 0)).thenReturn(false);
        assertFalse(graft.valid(owner, 1, 24));
        verify(world, never()).getBlockAt(anyInt(), anyInt(), anyInt());
        verify(world, never()).getBlockAt(any(Location.class));
    }

    @Test void removedOrChangedBlockBreaksLink() {
        when(block.getType()).thenReturn(Material.AIR);
        assertFalse(graft.valid(owner, 1, 24));
        when(block.getType()).thenReturn(Material.DIRT);
        assertFalse(graft.valid(owner, 1, 24));
    }

    @Test void worldChangesAndDistanceBreakLink() {
        when(mob.getLocation()).thenReturn(new Location(mock(World.class), 3, 64, 0));
        assertFalse(graft.valid(owner, 1, 24));
        when(mob.getLocation()).thenReturn(new Location(world, 30, 64, 0));
        assertFalse(graft.valid(owner, 1, 24));
        // Both can be near the anchor while too far from each other.
        when(mob.getLocation()).thenReturn(new Location(world, -20, 64, 0));
        when(owner.getLocation()).thenReturn(new Location(world, 20, 64, 0));
        assertFalse(graft.valid(owner, 1, 24));
    }

    @Test void offlineOrDeadOwnerBreaksLink() {
        when(owner.isOnline()).thenReturn(false);
        assertFalse(graft.valid(owner, 1, 24));
        when(owner.isOnline()).thenReturn(true);
        when(owner.isDead()).thenReturn(true);
        assertFalse(graft.valid(owner, 1, 24));
    }

    @Test void onlyExactBlockInSameWorldMatches() {
        assertTrue(graft.matches(block));
        when(block.getX()).thenReturn(1);
        assertFalse(graft.matches(block));
        when(block.getX()).thenReturn(0);
        when(block.getWorld()).thenReturn(mock(World.class));
        assertFalse(graft.matches(block));
    }
}
