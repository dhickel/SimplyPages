# SimplyPages

SimplyPages is a Java-first server-side rendering framework for teams that want predictable HTML output, minimal frontend complexity, and direct control over rendering behavior.

It is built for practical web apps: admin portals, internal tools, content-heavy systems, and data views where server-rendered HTML is a better fit than client-heavy stacks.

## Table of Contents

1. [Install with JitPack](#install-with-jitpack)
2. [Why Use It](#why-use-it)
3. [Install](#install)
4. [Static Page (Build Once, Serve Fast)](#1-static-page-build-once-serve-fast)
5. [Dynamic Page (Template + SlotKey + RenderContext)](#2-dynamic-page-template--slotkey--rendercontext)
6. [Editable Module Flow (Minimal)](#3-editable-module-flow-minimal)
7. [Custom Components and Modules (Scaffolding)](#4-custom-components-and-modules-scaffolding)
8. [Documentation](#documentation)
9. [Build and Test](#build-and-test)
10. [Docs TOC](#docs-toc)

## Install with JitPack

This verified snippet is for the older **v1.2.1 core release only**; it does not cover charts or establish JitPack availability for v1.3.0. Use JDK 21 or later. Add the JitPack repository and library dependency to your Maven POM:

```xml
<repositories>
  <repository>
    <id>jitpack.io</id>
    <url>https://jitpack.io</url>
  </repository>
</repositories>

<dependencies>
  <dependency>
    <groupId>com.github.dhickel.SimplyPages</groupId>
    <artifactId>simplypages</artifactId>
    <version>v1.2.1</version>
  </dependency>
</dependencies>
```

`SimplyPages` is the repository and `simplypages` is its library module. This dependency
imports the library without the Spring Boot site. Avoid the aggregate dependency
`com.github.dhickel:SimplyPages:v1.2.1`, which pulls all modules. JitPack requires no
clone or local install; its coordinates differ from the [local installation](#install)
coordinates for that release, `io.mindspice:simplypages:1.2.1`.

The first on-demand resolution may wait for a build. Check the
[JitPack build](https://jitpack.io/#dhickel/SimplyPages/v1.2.1) or see JitPack's
[multi-module project documentation](https://docs.jitpack.io/building/#multi-module-projects).

## Why Use It

- Server rendering first, not as an afterthought.
- UI composition in Java with fluent APIs.
- Strong dynamic rendering model with `Template`, `SlotKey`, and `RenderContext`.
- HTMX-friendly fragment update workflows.
- Editable module patterns for real-world content operations.

## Beta status

This checkout is a **controlled beta**, not an unqualified production-ready release.
The baseline is Java 21 or later, with local Chromium desktop/mobile-viewport checks; other browsers,
Windows, and remote CI are unverified. Review the [known issues and support boundaries](docs/reference/build-and-assets.md#beta-status-known-issues-and-support)
before adopting it. The current site examples are not a production security example.

## Install

Current release: `1.3.0`.

For a local build, use JDK 21 or later and install this checkout with
`./mvnw -pl simplypages install` before using the dependency. The GitHub release `v1.3.0` is intended to include binary, sources, and Javadoc JARs and POMs for both core and charts. Maven Central publication and website deployment are not part of this release.

```xml
<dependency>
  <groupId>io.mindspice</groupId>
  <artifactId>simplypages</artifactId>
  <version>1.3.0</version>
</dependency>
```

### Optional SVG charts

Build charts from this checkout with `./mvnw -pl simplypages-charts -am install`, then depend on `io.mindspice:simplypages-charts:1.3.0`; core is transitive. The existing remote `v1.2.1` tag predates charts, so it does not provide this artifact through JitPack or the release. Immutable charts support palettes, inherited CSS color overrides and legend controls, with grid, line-point and vertical stacked-bar options where applicable. See the [SVG charts reference](docs/reference/svg-charts.md) for examples and constraints.

## Requirements

- Build tool: use the checked-in Maven wrapper (`./mvnw`).
- Build and runtime: JDK 21 or later for both library consumers and the Spring Boot 4.1.1 site.
- Framework and site modules both target Java 21 bytecode, even when built with a later JDK.

## Quickstart path

1. [Clone/build locally](docs/getting-started/README.md), then run the
   [first-page tutorial](docs/tutorials/first-page.md) with its complete POM and Java source.
2. [Render dynamic data with slots](docs/tutorials/dynamic-page.md) in the same project.
3. [Serve pages and HTMX fragments](docs/how-to/serve-pages-and-fragments.md) in your HTTP host.
4. Build a [blog](docs/how-to/build-a-markdown-blog.md),
   [forum browser](docs/how-to/build-a-forum.md),
   [editable page](docs/how-to/build-user-editable-pages.md),
   [chat panel](docs/how-to/add-chat.md),
   [dashboard](docs/how-to/build-a-dashboard.md), or
   [server-validated form](docs/how-to/handle-form-submissions.md).

The sketches below illustrate the rendering model; the linked task guides contain
complete controllers and state their application security/storage prerequisites.
SimplyPages does not install authentication, CSRF verification, persistence, or
transport servers. The site's current examples are nondurable; application recipes are not installed sandbox routes.

## 1) Static Page (Build Once, Serve Fast)

```java
@Service
public class StaticPageService {
    private String homeHtml;

    @PostConstruct
    void init() {
        homeHtml = Page.builder()
            .addComponents(Header.H1("Welcome"))
            .addComponents(new Paragraph("This page was built once at startup."))
            .build()
            .render();
    }

    public String homeHtml() {
        return homeHtml;
    }
}

@GetMapping("/")
@ResponseBody
public String home(StaticPageService staticPages) {
    return staticPages.homeHtml();
}
```

## 2) Dynamic Page (Template + SlotKey + RenderContext)

```java
public final class UserCardView {
    public static final SlotKey<String> USER_NAME = SlotKey.of("user_name");
    public static final SlotKey<String> USER_ROLE = SlotKey.of("user_role");

    public static final Template USER_CARD_TEMPLATE = Template.of(
        new Div().withClass("user-card")
            .withChild(new HtmlTag("h2").withInnerText(USER_NAME))
            .withChild(new Paragraph().withChild(Slot.of(USER_ROLE)))
    );

    private UserCardView() {}
}

@GetMapping("/users/{id}/card")
@ResponseBody
public String userCard(@PathVariable String id) {
    User user = userService.load(id);

    RenderContext ctx = RenderContext.builder()
        .with(UserCardView.USER_NAME, user.name())
        .with(UserCardView.USER_ROLE, user.role())
        .build();

    return UserCardView.USER_CARD_TEMPLATE.render(ctx);
}
```

This pattern keeps structure stable and pushes per-request variability into typed slot values.

## 3) Editable Module Flow (Minimal)

```java
@GetMapping("/modules/{id}/edit")
@ResponseBody
public String editModule(@PathVariable String id, Principal principal) {
    ContentModule module = moduleService.loadContentModule(id);

    return AuthWrapper.requireForEdit(
        () -> authChecker.canEdit(id, principal.getName()),
        () -> EditModalBuilder.create()
            .withTitle("Edit Module")
            .withModuleId(id)
            .withEditable(module)
            .withSaveUrl("/modules/" + id + "/save")
            .withDeleteUrl("/modules/" + id + "/delete")
            .withPageContainerId("page-content")
            .withModalContainerId("edit-modal-container")
            .build()
            .render()
    );
}

@PostMapping("/modules/{id}/save")
@ResponseBody
public String saveModule(@PathVariable String id, @RequestParam Map<String, String> formData,
                         Principal principal) {
    if (principal == null || !authChecker.canEdit(id, principal.getName())) {
        throw new ResponseStatusException(HttpStatus.FORBIDDEN);
    }
    ContentModule module = moduleService.loadContentModule(id);

    ValidationResult vr = module.validate(formData);
    if (!vr.isValid()) {
        return new Div().withId("edit-errors").withAttribute("hx-swap-oob", "true")
            .withChild(Alert.danger(String.join(", ", vr.getErrors()))).render();
    }

    module.applyEdits(formData);
    moduleService.save(module);

    String closeModal = new Div().withId("edit-modal-container")
        .withAttribute("hx-swap-oob", "true").render();
    String updateModule = new Div().withId("container-" + id)
        .withAttribute("hx-swap-oob", "true").withChild(module).render();
    return closeModal + updateModule;
}
```

The page must already contain `edit-errors`, `edit-modal-container`, and the distinct
`container-<id>` module wrapper. The save example assumes HTTP-layer CSRF validation and
request-owned module instances; error updates use OOB because the modal saves with
`hx-swap="none"`. `ResponseStatusException` and `HttpStatus` are Spring types.

The default shell loads the framework modal assets. Focus enters an inserted edit dialog,
Tab stays contained, and Escape or Close returns to the connected launcher. Editing modals
disable backdrop dismissal; external/OOB removal also restores focus when the launcher
survives. See the [Modal contract](docs/reference/components-and-modules-catalog.md#modal).

## 4) Custom Components and Modules (Scaffolding)

Keep custom primitives small and modules focused.

```java
// Custom primitive component (scaffolding)
public class StatusPill extends HtmlTag {
    public StatusPill() { super("span"); }

    public static StatusPill create(String label) {
        StatusPill pill = new StatusPill();
        pill.withClass("status-pill");
        pill.withInnerText(label);
        return pill;
    }
}

// Custom module (scaffolding)
public class ProfileSummaryModule extends Module {
    private String titleText;

    public ProfileSummaryModule() {
        super("div");
        withClass("profile-summary-module");
    }

    public static ProfileSummaryModule create() { return new ProfileSummaryModule(); }

    public ProfileSummaryModule withTitleText(String titleText) {
        this.titleText = titleText;
        return this;
    }

    @Override
    protected void buildContent() {
        if (titleText != null) {
            super.withChild(Header.H3(titleText));
        }
        super.withChild(StatusPill.create("Active"));
    }
}
```

## Documentation

Start at the [documentation home](docs/README.md), organized by reader need:

- [Getting started](docs/getting-started/README.md): local build → tutorials → HTTP → application tasks.
- [Tutorials](docs/tutorials/README.md): runnable first page and dynamic rendering lessons.
- [How-to guides](docs/how-to/README.md): blog, forum, editing, chat, dashboard, forms, and maintenance.
- [Reference](docs/reference/README.md): APIs, constraints, defaults, and assets.
- [Explanation](docs/explanation/README.md): rendering, reuse, security, and integration.

The [complete index](docs/INDEX.md) includes the existing topic-based guides.
The official site groups working examples at `/demos`: components, layout, modules,
builders, and feature integrations. Its explicit source-checked catalog covers 141 public
core types: 49 components/layout types, 19 modules, 6 builders, and 67 supporting contracts. The optional charts module adds four components and six data/options records, for 151 catalog types total.
These counts describe the catalog scope, not a quality or production-readiness metric.
The running site serves bundled guides at `/docs`; `/api` links to the native generated
Javadocs at `/javadocs/index.html` and chart Javadocs at `/javadocs-charts/index.html`.

Editing and forum use temporary, session-owned sandboxes; chat has its own session-owned
conversation. The site implements same-origin and CSRF checks and browser token wiring.
Simulated roles are not authentication. State is not durable, and the site provides no rate protection or production
security guarantee. If a sandbox expires, `/demos/recovery` offers an explicit editing/forum
reset; chat uses its own Start New control. Actions are not automatically replayed.

## Build and Test

```bash
./mvnw clean install
./mvnw clean verify
./mvnw test
./mvnw -pl simplypages test
./build-site.sh
java -jar site/target/simplypages-site.jar
```

Use the checksum-pinned Maven wrapper with JDK 21 or later for all modules, which target Java 21
bytecode. `build-site.sh` skips tests,
cleans and packages the reactor, then uses Python 3 to verify packaged docs and API resource
inventories and bytes. Python is not required to run the portable JAR. Because skipped tests do
not produce browser fixtures, run the fixture-producing tests before browser checks.
`deploy.sh` is a local-only, no-argument forwarding wrapper; it does not deploy remotely. See the
[build and browser-test guide](docs/how-to/build-test-and-document.md) for fresh-package requirements.

## Docs TOC

See the [complete documentation index](docs/INDEX.md).
