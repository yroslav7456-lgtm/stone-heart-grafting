package ua.stoneheart;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Properties;
import java.util.regex.Pattern;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MessagesTest {
    private Properties bundle(String language) throws IOException {
        Properties result = new Properties();
        try (var reader = Files.newBufferedReader(Path.of("src/main/lang", language, "messages.properties"), StandardCharsets.UTF_8)) {
            result.load(reader);
        }
        return result;
    }

    @Test void bothLanguagesHaveTheSameCompleteKeySet() throws IOException {
        assertEquals(bundle("en").stringPropertyNames(), bundle("uk").stringPropertyNames());
    }

    @Test void placeholderTypesAndOrderMatch() throws IOException {
        Properties en = bundle("en"), uk = bundle("uk");
        Pattern placeholders = Pattern.compile("%[ds]");
        for (String key : en.stringPropertyNames()) {
            assertEquals(placeholders.matcher(en.getProperty(key)).results().map(m -> m.group()).toList(),
                    placeholders.matcher(uk.getProperty(key)).results().map(m -> m.group()).toList(), key);
        }
    }

    @Test void everyMessageCanBeFormattedInBothLanguages() throws IOException {
        for (String language : new String[]{"en", "uk"}) {
            Properties bundle = bundle(language);
            Messages messages = new Messages(Files.newInputStream(Path.of("src/main/lang", language, "messages.properties")));
            for (String key : bundle.stringPropertyNames()) {
                var matcher = Pattern.compile("%([ds])").matcher(bundle.getProperty(key));
                var args = new ArrayList<Object>();
                while (matcher.find()) args.add(matcher.group(1).equals("d") ? 15L : "3.5");
                assertFalse(messages.get(key, args.toArray()).isBlank(), language + ":" + key);
            }
        }
    }

    @Test void everyMessageKeyUsedInJavaExists() throws IOException {
        Properties en = bundle("en");
        Pattern keys = Pattern.compile("\"((?:end|error|help|needle|hud|bar|cast|cooldown|select|spell)\\.[a-z0-9.-]+)\"");
        try (var sources = Files.list(Path.of("src/main/java/ua/stoneheart"))) {
            for (Path source : sources.filter(p -> p.toString().endsWith(".java")).toList()) {
                var matcher = keys.matcher(Files.readString(source));
                while (matcher.find()) assertTrue(en.containsKey(matcher.group(1)), source + ":" + matcher.group(1));
            }
        }
    }

    @Test void englishTextContainsNoUntranslatedCyrillic() throws IOException {
        Properties en = bundle("en");
        for (String key : en.stringPropertyNames()) {
            String value = en.getProperty(key);
            assertFalse(Pattern.compile("\\p{IsCyrillic}").matcher(value).find(), value);
        }
    }

    @Test void packagedDefaultIsEnglishAndUsesUtf8() {
        Messages messages = new Messages();
        assertEquals("en", messages.get("language"));
        assertEquals("Foreign Wound Needle", messages.get("needle.name"));
        assertEquals("Foreign Wound · 15 s · transferred 3.5 ♥", messages.get("bar.active", 15, "3.5"));
    }

    @Test void bothConfigsHaveIdenticalGameplayValues() {
        var en = YamlConfiguration.loadConfiguration(Path.of("src/main/lang/en/config.yml").toFile());
        var uk = YamlConfiguration.loadConfiguration(Path.of("src/main/lang/uk/config.yml").toFile());
        assertEquals(en.getValues(true), uk.getValues(true));
    }
}
