package ua.stoneheart;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Properties;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

/** One UTF-8 bundle per artifact; both releases execute identical Java classes. */
final class Messages {
    private final Properties values = new Properties();

    Messages() { this(Messages.class.getResourceAsStream("/messages.properties")); }

    Messages(InputStream input) {
        if (input == null) throw new IllegalStateException("Missing messages.properties");
        try (var reader = new InputStreamReader(input, StandardCharsets.UTF_8)) {
            values.load(reader);
        } catch (IOException error) {
            throw new IllegalStateException("Cannot load messages.properties", error);
        }
    }

    String get(String key, Object... args) {
        String value = values.getProperty(key);
        if (value == null) throw new IllegalArgumentException("Missing message: " + key);
        return String.format(Locale.ROOT, value, args);
    }

    void tell(Player player, String key, Object... args) {
        player.sendMessage(Component.text(get("prefix") + " ", NamedTextColor.LIGHT_PURPLE)
                .append(Component.text(get(key, args), NamedTextColor.GRAY)));
    }
}
