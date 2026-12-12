package de.quadrixyt.qavlen.menu;

import net.kyori.adventure.text.Component;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import kotlin.Unit;

class MenuApiJavaTest {
    @Test
    void javaBuilderCreatesAnImmutableMenuDefinition() {
        MenuSpec<String, String> menu = MenusApi.<String, String>builder("java", Component.text("Java"), 1)
            .item(0, "hello", click -> assertEquals("viewer", click.getPlayer()))
            .build();

        assertEquals("java", menu.getId());
        assertEquals(9, menu.getSize());
        assertEquals(Component.text("Java"), menu.getTitle());
    }

    @Test
    void javaCanReuseMenuTemplates() {
        JavaMenuTemplate<String, String> template = MenusApi.<String, String>template(
            new MenuLayout(1, List.of(0), Set.of()),
            builder -> builder.item(0, "shared", click -> { })
        );
        MenuSpec<String, String> menu = MenusApi.<String, String>builder("template", Component.text("Template"), template).build();

        assertEquals(1, menu.getSlots().size());
        assertEquals(List.of(0), menu.getLayout().getContentSlots());
    }

    @Test
    void javaCanReturnAnAsyncClickAction() {
        MenuSpec<String, String> menu = MenusApi.<String, String>builder("async", Component.text("Async"), 1)
            .itemAsync(0, "hello", click -> CompletableFuture.completedFuture(Unit.INSTANCE))
            .build();

        assertEquals("async", menu.getId());
    }
}
