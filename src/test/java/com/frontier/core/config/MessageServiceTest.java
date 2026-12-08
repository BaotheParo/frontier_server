package com.frontier.core.config;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Server;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.lang.reflect.Proxy;
import java.lang.reflect.Field;
import java.util.Map;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MessageServiceTest {

    private static final Logger LOGGER = Logger.getLogger(MessageServiceTest.class.getName());
    private static final PlainTextComponentSerializer PLAIN = PlainTextComponentSerializer.plainText();

    private static MessageService createService(Path tempDir) {
        return new MessageService(
                tempDir,
                () -> MessageService.class.getClassLoader().getResourceAsStream(MessageService.FILE_NAME),
                LOGGER
        );
    }

    @Test
    void loadsBundledMessagesAndRendersCoreKeys(@TempDir Path tempDir) {
        MessageService service = createService(tempDir);

        assertTrue(service.keyCount() >= 20, "Expected at least 20 bundled Vietnamese keys");
        Component prefix = service.render("prefix");
        Component green = service.render("zone.entered_green");

        assertNotNull(prefix);
        assertFalse(PLAIN.serialize(prefix).isBlank());
        assertTrue(PLAIN.serialize(green).contains("Vòng Xanh"));
    }

    @Test
    void placeholderValuesCannotInjectMiniMessageTags(@TempDir Path tempDir) {
        MessageService service = createService(tempDir);
        String malicious = "<red><bold>HACK";

        Component rendered = service.render("trait.changed", Map.of("trait", malicious));
        String plain = PLAIN.serialize(rendered);

        assertTrue(plain.contains(malicious), "Malicious tag text must render literally: " + plain);
        assertFalse(containsRedBoldLiteralNode(rendered), "Injected tags must not be parsed as formatting");
    }

    @Test
    void missingKeyReturnsVisibleSafeFallbackWithoutThrowing(@TempDir Path tempDir) {
        MessageService service = createService(tempDir);

        Component fallback = service.render("does.not.exist");
        assertNotNull(fallback);
        assertTrue(PLAIN.serialize(fallback).contains("does.not.exist"));
        assertEquals("[missing:does.not.exist]", service.raw("does.not.exist"));
    }

    @Test
    void overrideFileTakesPrecedenceAndReloadPicksUpDiskEditsWithDefaultFallback(@TempDir Path tempDir)
            throws Exception {
        MessageService service = createService(tempDir);
        Path override = tempDir.resolve(MessageService.FILE_NAME);
        assertTrue(Files.isRegularFile(override));

        Files.writeString(override, "prefix: \"<aqua>[Custom]</aqua> \"\n", StandardCharsets.UTF_8);
        service.reload();

        assertEquals("[Custom] ", PLAIN.serialize(service.render("prefix")));
        // Key omitted from override still falls back to bundled default
        assertTrue(PLAIN.serialize(service.render("zone.entered_red")).contains("Vòng Đỏ"));

        Files.writeString(override, "prefix: \"<yellow>[Reloaded]</yellow> \"\n", StandardCharsets.UTF_8);
        service.reload();
        assertEquals("[Reloaded] ", PLAIN.serialize(service.render("prefix")));
    }

    @Test
    void utf8VietnameseOverrideSurvivesReload(@TempDir Path tempDir) throws Exception {
        MessageService service = createService(tempDir);
        Path override = tempDir.resolve(MessageService.FILE_NAME);

        Files.writeString(override, "prefix: \"Xin chào Việt Nam\"\n", StandardCharsets.UTF_8);
        service.reload();

        assertEquals("Xin chào Việt Nam", PLAIN.serialize(service.render("prefix")));
    }

    @Test
    void clickAndFormattingTagsInPlaceholderRemainLiteral(@TempDir Path tempDir) {
        MessageService service = createService(tempDir);
        String malicious = "<click:run_command:/op%20evil><red>X";

        Component rendered = service.render("trait.changed", Map.of("trait", malicious));

        assertTrue(PLAIN.serialize(rendered).contains(malicious));
        assertFalse(hasClickEvent(rendered), "Placeholder text must not create a click event");
        assertFalse(hasRedStyle(rendered), "Placeholder text must not inject a red style");
    }

    @Test
    void nullBlankAndMissingKeysReturnSafeFallbacks(@TempDir Path tempDir) {
        MessageService service = createService(tempDir);

        assertEquals("[missing:]", PLAIN.serialize(service.render(null)));
        assertEquals("[missing:]", PLAIN.serialize(service.render("  ")));
        assertEquals("[missing:unknown.key]", PLAIN.serialize(service.render("unknown.key")));
        assertEquals("[missing:]", service.raw(null));
        assertEquals("[missing:]", service.raw(" \t"));
    }

    @Test
    void malformedOverrideFallsBackToBundledDefaults(@TempDir Path tempDir) throws Exception {
        MessageService service = createService(tempDir);
        Path override = tempDir.resolve(MessageService.FILE_NAME);
        String bundledGreenMessage = PLAIN.serialize(service.render("zone.entered_green"));
        Field serverField = Bukkit.class.getDeclaredField("server");
        serverField.setAccessible(true);
        Object previousServer = serverField.get(null);
        Server testServer = (Server) Proxy.newProxyInstance(
                Server.class.getClassLoader(),
                new Class<?>[]{Server.class},
                (proxy, method, args) -> method.getName().equals("getLogger") ? LOGGER : null
        );

        Files.writeString(override, "broken: [unterminated\n", StandardCharsets.UTF_8);
        serverField.set(null, testServer);
        try {
            service.reload();
        } finally {
            serverField.set(null, previousServer);
        }

        assertEquals(bundledGreenMessage, PLAIN.serialize(service.render("zone.entered_green")));
        assertTrue(service.keyCount() >= 20);
    }

    private static boolean containsRedBoldLiteralNode(Component component) {
        if (PLAIN.serialize(component).equals("HACK")
                && NamedTextColor.RED.equals(component.color())
                && component.decoration(TextDecoration.BOLD) == TextDecoration.State.TRUE) {
            return true;
        }
        for (Component child : component.children()) {
            if (containsRedBoldLiteralNode(child)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasClickEvent(Component component) {
        if (component.clickEvent() != null) {
            return true;
        }
        return component.children().stream().anyMatch(MessageServiceTest::hasClickEvent);
    }

    private static boolean hasRedStyle(Component component) {
        if (NamedTextColor.RED.equals(component.color())) {
            return true;
        }
        return component.children().stream().anyMatch(MessageServiceTest::hasRedStyle);
    }
}
