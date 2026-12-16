package ua.stoneheart;

import org.bukkit.damage.DamageSource;
import org.bukkit.entity.Mob;
import org.bukkit.event.entity.EntityDamageEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DamageRelayTest {
    DamageRelay relay;
    EntityDamageEvent original, delivered;
    DamageSource damageSource;
    Mob recipient;

    @BeforeEach void setup() {
        relay = new DamageRelay();
        original = mock(EntityDamageEvent.class);
        delivered = mock(EntityDamageEvent.class);
        damageSource = mock(DamageSource.class);
        recipient = mock(Mob.class);
        when(original.getDamage()).thenReturn(7.0);
        when(original.getDamageSource()).thenReturn(damageSource);
        when(delivered.getEntity()).thenReturn(recipient);
    }

    @Test void transfersRawDamageAndOriginalDamageSourceOnce() {
        doAnswer(ignored -> {
            assertTrue(relay.active());
            relay.observe(delivered);
            return null;
        }).when(recipient).damage(7.0, damageSource);
        assertTrue(relay.transfer(original, recipient));
        verify(recipient, times(1)).damage(7.0, damageSource);
        verify(original, never()).getFinalDamage();
        assertFalse(relay.active());
    }

    @Test void receiverProtectionCancellationIsReported() {
        when(delivered.isCancelled()).thenReturn(true);
        doAnswer(ignored -> { relay.observe(delivered); return null; })
                .when(recipient).damage(7.0, damageSource);
        assertFalse(relay.transfer(original, recipient));
        assertFalse(relay.active());
    }

    @Test void vanillaHurtCooldownOrInnateImmunityDoesNotBounceDamageBack() {
        assertTrue(relay.transfer(original, recipient));
        assertFalse(relay.active());
    }

    @Test void recursionIsRejectedAndGuardAlwaysClears() {
        doAnswer(ignored -> {
            assertThrows(IllegalStateException.class, () -> relay.transfer(original, recipient));
            throw new IllegalArgumentException("simulated plugin failure");
        }).when(recipient).damage(7.0, damageSource);
        assertThrows(IllegalArgumentException.class, () -> relay.transfer(original, recipient));
        assertFalse(relay.active());
    }

    @Test void unrelatedCancelledDamageCannotPoisonTransfer() {
        EntityDamageEvent unrelated = mock(EntityDamageEvent.class);
        when(unrelated.getEntity()).thenReturn(mock(Mob.class));
        when(unrelated.isCancelled()).thenReturn(true);
        doAnswer(ignored -> { relay.observe(unrelated); return null; })
                .when(recipient).damage(7.0, damageSource);
        assertTrue(relay.transfer(original, recipient));
    }
}
