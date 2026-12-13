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
    void javaCanComposeReusableSlotComponents() {
        MenuSpec<String, String> menu = MenusApi.<String, String>builder(
            "component",
            Component.text("Component"),
            1
        )
            .component(component -> component.item(0, "shared", click -> { }))
            .build();

        assertEquals("shared", menu.getSlots().get(0).getItem().item("viewer", new MenuState()).toCompletableFuture().join());
    }

    @Test
    void javaCanUseTypedSessionKeys() {
        MenuHost<String, String> host = new MenuHost<>() {
            @Override
            public void execute(String player, Runnable action) {
                action.run();
            }

            @Override
            public void render(String player, MenuSpec<String, String> menu, MenuSession<String, String> session,
                               java.util.Map<Integer, ? extends String> items) { }

            @Override
            public void close(String player) { }

            @Override
            public AutoCloseable repeat(String player, long ticks, Runnable action) {
                return () -> { };
            }
        };
        MenuRuntime<String, String> runtime = new MenuRuntime<>(host, failure -> { });
        MenuSession<String, String> session = runtime.open(
            "viewer",
            MenusApi.<String, String>builder("typed", Component.text("Typed"), 1).build()
        );
        MenuKey<String> selected = MenuKey.of("selected", String.class);

        session.put(selected, "blue");

        assertEquals("blue", session.get(selected));
        runtime.close();
    }

    @Test
    void javaCanReturnAnAsyncClickAction() {
        MenuSpec<String, String> menu = MenusApi.<String, String>builder("async", Component.text("Async"), 1)
            .itemAsync(0, "hello", click -> CompletableFuture.completedFuture(Unit.INSTANCE))
            .build();

        assertEquals("async", menu.getId());
    }

    @Test
    void javaCanConfigureAnAsyncServerSidePageSource() {
        MenuSpec<String, String> menu = MenusApi.<String, String>builder(
            "paged",
            Component.text("Paged"),
            1
        )
            .pagination(
                List.of(0, 1),
                2,
                (player, page, pageSize, state) -> CompletableFuture.completedFuture(
                    new MenuPage<>(List.of(page == 0 ? "first" : "last"), 2)
                ),
                (player, value) -> value
            )
            .build();

        assertEquals(List.of(0, 1), menu.getPageSlots());
        assertEquals(1, menu.getInitialPageCount());
    }

    @Test
    void javaCanUsePatternLayoutsAndSessionNavigation() {
        MenuLayout layout = MenuLayout.fromPattern("#########", "#.......#");
        MenuSpec<String, String> child = MenusApi.<String, String>builder(
            "child",
            Component.text("Child"),
            2
        ).build();
        MenuSpec<String, String> parent = MenusApi.<String, String>builder(
            "parent",
            Component.text("Parent"),
            2
        )
            .template(MenusApi.template(layout, builder -> { }))
            .item(10, "Open child", click -> click.getSession().open(child))
            .build();

        assertEquals(7, parent.getLayout().getContentSlots().size());
        assertEquals("parent", parent.getId());
    }
}
