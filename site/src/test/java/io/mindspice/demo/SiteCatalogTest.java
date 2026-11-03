package io.mindspice.demo;

import io.mindspice.demo.pages.*;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;
import java.nio.file.*;
import java.util.*;
import java.util.regex.Pattern;
import static org.junit.jupiter.api.Assertions.*;

class SiteCatalogTest {
    @Test void explicitManifestMatchesEveryPublicBuiltinAndSupportingContract() throws Exception {
        Path root = Path.of("../simplypages/src/main/java/io/mindspice/simplypages");
        if (!Files.isDirectory(root)) root = Path.of("simplypages/src/main/java/io/mindspice/simplypages");
        Set<String> actual = new TreeSet<>();
        var declaration = Pattern.compile("(?m)^public (?:abstract |final |sealed )?(?:class|interface|enum|record) ");
        for (String pkg : List.of("components", "layout", "modules", "builders", "editing", "core")) {
            try (var files = Files.walk(root.resolve(pkg))) {
                for (Path file : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                    if (declaration.matcher(Files.readString(file)).find()) actual.add("io.mindspice.simplypages." + root.relativize(file).toString().replace('/', '.').replace(".java", ""));
                }
            }
        }
        Path repository = root;
        while (repository.getParent() != null && !(Files.isRegularFile(repository.resolve("pom.xml"))
            && Files.isDirectory(repository.resolve("simplypages-charts")))) repository = repository.getParent();
        Path charts = repository.resolve("simplypages-charts/src/main/java/io/mindspice/simplypages/charts");
        try (var files = Files.walk(charts)) {
            for (Path file : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                if (declaration.matcher(Files.readString(file)).find()) actual.add("io.mindspice.simplypages.charts." + charts.relativize(file).toString().replace('/', '.').replace(".java", ""));
            }
        }
        Set<String> declared = new TreeSet<>();
        SiteCatalog.examples().forEach(e -> assertTrue(declared.add(e.symbol().getName()), "duplicate " + e.symbol()));
        FeatureCatalog.contracts().forEach(e -> assertTrue(declared.add(e.symbol()), "duplicate " + e.symbol()));
        assertEquals(actual, declared, "New public built-ins need explicit working catalog coverage, not an automatic class listing");
        for (String name : declared) Class.forName(name);
        assertEquals(19, SiteCatalog.examples().stream().filter(e -> e.category().equals("Modules")).count());
        assertEquals(6, SiteCatalog.examples().stream().filter(e -> e.category().equals("Builders")).count());
        assertEquals(151, declared.size());
    }

    @Test void everyOrdinaryExampleHasRealPreviewEscapedSourceAndExactReferences() {
        for (String route : SiteCatalog.routes()) {
            if (route.startsWith("/demos/features/")) continue;
            var doc = Jsoup.parse(SiteCatalog.render(route));
            assertEquals(1, doc.select("h1").size(), route);
            for (var entry : SiteCatalog.examples().stream().filter(e -> e.route().equals(route)).toList()) {
                var section = doc.getElementById(entry.id());
                assertNotNull(section, entry.destination());
                assertFalse(section.select("[data-example-preview] > *").isEmpty(), entry.destination());
                assertFalse(section.select("code").text().isBlank(), entry.destination());
                assertTrue(section.select("a[href]").stream().anyMatch(a -> a.attr("href").equals(entry.api())));
                assertTrue(section.select("a[href]").stream().anyMatch(a -> a.attr("href").equals(entry.docs())));
                assertTrue(section.select("script").isEmpty(), "Source must be escaped");
            }
        }
    }

    @Test void purposeLedCollectionsPreserveEveryOriginalSpecimenAndUniqueTargets() {
        Set<String> covered = new HashSet<>();
        for (var category : DemoNavigation.categories()) {
            if (category.members().isEmpty()) continue;
            var doc = Jsoup.parse(SiteCatalog.render(category.route()));
            assertEquals(1, doc.select("h1").size(), category.route());
            Set<String> ids = new HashSet<>();
            doc.select("[id]").forEach(element -> assertTrue(ids.add(element.id()), category.route() + " duplicate " + element.id()));
            for (var example : DemoNavigation.examples(category)) {
                assertTrue(covered.add(example.symbol().getName()));
                var original = Jsoup.parse(SiteCatalog.render(example.route())).getElementById(example.id());
                assertEquals(normalizeGeneratedIds(original.outerHtml()), normalizeGeneratedIds(doc.getElementById(example.id()).outerHtml()), example.destination());
            }
        }
        assertEquals(27, covered.size(), "The grouped pages retain the original 17 modules and six builders plus four chart components");
    }

    private String normalizeGeneratedIds(String html) {
        var ids = new LinkedHashMap<String, String>();
        return Pattern.compile("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}").matcher(html)
            .replaceAll(match -> ids.computeIfAbsent(match.group(), key -> "generated-" + ids.size()));
    }

    @Test void homeIsABoundedShowcaseAndDemoNavigationExposesCurrentFamilyAndSubsections() {
        var home = Jsoup.parse(new HomePage().render());
        assertEquals(7, home.select(".sp-site-category-card").size());
        assertEquals(3, home.select(".sp-site-workflow-card").size());
        assertTrue(home.select(".sp-site-directory, [data-catalog-symbol]").isEmpty());
        assertTrue(home.select(".sp-site-home-example .content-module").size() > 0);
        for (var category : DemoNavigation.categories()) {
            var shell = Jsoup.parse(SiteShell.render(category.title(), category.route(), "Content"));
            assertEquals("/demos", shell.selectFirst(".sp-site-nav [aria-current]").attr("href"));
            assertEquals(category.route(), shell.selectFirst(".sp-site-demo-sidebar [aria-current]").attr("href"));
            assertEquals(1, shell.select(".sp-site-demo-sidebar details > summary").size());
            assertTrue(shell.select(".sp-site-demo-sidebar a[hx-get]").isEmpty(), "Chat and all categories use document navigation");
            assertEquals(19, shell.select(".sp-site-nav-group > a").size(), "Navigate families, not all 151 symbols");
        }
        var old = Jsoup.parse(SiteShell.render("Content", "/demos/modules/content", SiteCatalog.render("/demos/modules/content")));
        assertEquals("/demos/modules/reading", old.selectFirst(".sp-site-demo-sidebar [aria-current]").attr("href"));
        assertNotNull(old.selectFirst(".sp-site-nav-sections a[href='/demos/modules/reading#contentmodule']"));
        assertTrue(Jsoup.parse(SiteShell.render("Home", "/", home.outerHtml())).select(".sp-site-demo-sidebar").isEmpty());
    }

    @Test void chartCatalogAndRefreshShareADiscoverableFamilyAndExactApiReferences() {
        var category = DemoNavigation.current("/demos/components/charts");
        assertSame(category, DemoNavigation.current("/demos/features/charts"));
        for (String route : List.of("/demos/components/charts", "/demos/features/charts")) {
            var sidebar = Jsoup.parse(DemoNavigation.sidebar(route).render());
            assertEquals(category.route(), sidebar.selectFirst("[aria-current=page]").attr("href"));
            assertNotNull(sidebar.selectFirst("a[href='/demos/features/charts#chart-data']"));
            assertNotNull(sidebar.selectFirst("a[href='/demos/features/charts#chart-families']"));
        }
        var references = Jsoup.parse(FeatureCatalog.references("charts"));
        assertEquals(6, references.select("a[href]").size());
        for (var contract : FeatureCatalog.contracts().stream().filter(c -> c.feature().equals("charts")).toList()) {
            assertEquals("/javadocs-charts/io/mindspice/simplypages/charts/" + contract.name() + ".html", contract.api());
            assertEquals("/docs/reference/svg-charts.md", contract.docs());
            assertNotNull(references.selectFirst("a[href='" + contract.api() + "']"));
        }
    }

    @Test void presentationPreservesNativeDraftBytesAndUsesOneLiteralTokenPerPostForm() {
        String draft = "<textarea name=\"text\">\n\nA &lt; B\n</textarea>";
        String decorated = SiteTokenPresentation.decorate("<form hx-post=\"/editing-demo/save/module9\">" + draft + "</form><button hx-delete=\"/editing-demo/delete/module9\">Delete</button>", "token-123");
        assertTrue(decorated.contains(draft));
        var doc = Jsoup.parse(decorated);
        assertEquals(1, doc.select("form input[name=_csrf]").size());
        assertEquals("token-123", doc.selectFirst("input[name=_csrf]").val());
        assertEquals("{\"X-Sandbox-CSRF\":\"token-123\"}", doc.selectFirst("button").attr("hx-headers"));
        assertEquals("post", doc.selectFirst("form").attr("method"));
        assertEquals("/editing-demo/save/module9", doc.selectFirst("form").attr("action"));
        assertFalse(SiteTokenPresentation.decorate("<form method=\"GET\" action=\"/forum\"></form>", "token-123").contains("name=\"_csrf\""));
    }
}
