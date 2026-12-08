# CLAUDE.md

WebStorm/IntelliJ plugin for [honey-style](https://github.com/React-Hive/honey-style): color
swatches, navigation and completion for theme color paths, plus `@honey-*` at-rule support.

The plugin is deliberately named for the library, not for one feature, so it can grow past colors.

## Tech stack

Java 25, Gradle (wrapper), IntelliJ Platform Gradle Plugin 2.x. No Kotlin — see the build
constraint below.

## Commands

| Task | Command |
| --- | --- |
| Build the installable zip | `./gradlew buildPlugin` |
| Run unit tests | `./gradlew test` |
| Try it in a sandbox IDE | `./gradlew runIde` |

Artifact: `build/distributions/honey-style-plugin-<version>.zip`.

## Build constraints

- **The platform ships Java 25 bytecode** (class file major 69). The plugin must be compiled by a
  JDK 25, and cannot target an older release. `org.gradle.java.home` in `gradle.properties` points
  at WebStorm's bundled JetBrains Runtime so no separate JDK is required.
- **The plugin compiles against the locally installed WebStorm** via `local(...)` in
  `build.gradle.kts`, not a downloaded IDE distribution. Override with `-PplatformLocalPath=...`
  or `WEBSTORM_HOME`.
- Java was chosen over Kotlin deliberately: the Kotlin Gradle plugin lags new JVM targets, and
  jvmTarget 25 is not reliably available. `javac` from the JBR handles it with no version matrix.
- `instrumentCode = false` — there are no `.form` files, and this avoids pulling the instrumenter.
- `untilBuild` is intentionally unset so an IDE upgrade does not disable the plugin.

## Architecture

Source lives in `src/main/java/com/reacthive/honeystyle/`.

```
HoneyThemeIndexer   discovers + parses theme files -> HoneyThemeModel
HoneyThemeService   project service, caches the model
HoneyThemeModel     palette + breakpoint keys
HoneyPalette        path -> HoneyColorEntry lookup, nearest-token search
HoneyColorPaths     recognises a color path at a PSI leaf
CssColorParser      CSS color literal -> java.awt.Color

HoneyPathMatcher    longest sub-path of a dotted token that exists in the palette

HoneyElementColorProvider              swatch + picker for JS expressions
HoneyTemplateColorLineMarkerProvider   swatch for bare paths inside template literals
HoneyColorGotoDeclarationHandler       Cmd+Click -> the property holding the value
HoneyColorCompletionContributor        path completion with color swatches
HoneyAtRuleCompletionContributor       @honey-* at-rules and their parameters
HoneyAtRuleDocumentationProvider       hover / Ctrl+Q docs for @honey-* rules and completion items
HoneyAtRules        at-rule metadata, plus a port of honey's transformers for exact output
HoneyBreakpoint     a theme.breakpoints entry, with its CSS value
HoneyStyleSettings / HoneyStyleConfigurable   per-project settings
```

Extension points are registered in `src/main/resources/META-INF/plugin.xml`.

## Things that are easy to get wrong

**One swatch per expression.** `ElementColorProvider.getColorFrom` is called for *every* PSI
element, so `HoneyElementColorProvider` handles leaves only (`getFirstChild() == null`). Handling
both a leaf and its parent produces duplicate gutter icons. It also pre-filters on parent type
before touching the palette, because this runs on every identifier in the file.

**The palette cache must not depend on `PsiModificationTracker.MODIFICATION_COUNT.`** That fires on
every keystroke anywhere in the project and would re-scan the file index constantly. `HoneyThemeService`
depends on the theme `PsiFile`s that were actually parsed, plus `VFS_STRUCTURE_MODIFICATIONS` (so a
newly added theme file is noticed), the settings tracker, and the `DumbService` tracker (so the
empty result returned during indexing expires afterwards).

**Template literals need a `LineMarkerProvider`, not `ElementColorProvider`.** A template chunk is a
single PSI element spanning many lines, so each occurrence needs its own `TextRange`. Markers are
anchored on the leaf returned by `findElementAt` — the platform expects a leaf element.
`JSStringTemplateExpression.getStringRanges()` excludes `${...}` interpolations, which is why an
interpolated path does not get two swatches; the code tolerates both relative and absolute ranges
because that contract is not guaranteed.

**Two palettes can declare the same path.** portalui has the current `theme.colors`
(`primary.royalBlue`) plus a deprecated `colors` object that reuses names like
`secondary.light` for different values. `HoneyPalette` therefore indexes entries both by bare path
and by `<root>.<path>`. `colors2` is deliberately excluded from indexing - it collides with the
deprecated `colors` object on paths like `secondary.light` while holding different values.
`HoneyThemeIndexer.score` ranks candidate files so mocks, docs and build output lose to real theme
sources, with a `honey` bonus breaking ties toward the current palette.

**`setColorTo` snaps rather than overwrites.** Only theme tokens are valid in these positions, so
picking a color rewrites the path to the nearest palette entry. It edits through the `Document`
rather than a PSI factory, and replaces only the path segment — replacing the whole reference would
destroy the qualifier in `useHoneyStyle().colors.primary.royalBlue`.

**A honey color path is exactly `group.name`.** `HoneyColorKey` is
`` `${ColorType}.${keyof HoneyColors[ColorType]}` ``, and `resolveColor` destructures only two parts
of `colorInput.split('.')`, so `button.accent.filled.color` resolves `theme.colors.button.accent` -
undefined. `HoneyThemeIndexer` therefore records a color only at `COLOR_DEPTH` and recurses only at
`GROUP_DEPTH`; anything deeper is not a path and must never be offered.

**Only a `colors` property of a theme object is a palette.** portalui's deprecated palettes are
standalone `const colors` / `const colors2` variables reached through `theme.mg`, so even their
two-segment paths (`primary.main`) never resolve in a honey position. `paletteRootName` requires the
parent to be a `JSProperty` for that reason. A project that assigns its palette to a variable and
references it by shorthand would need that relaxed.

**TypeScript already covers most completion.** honey-style's `HoneyColorKey` is
`` `${ColorType}.${keyof HoneyColors[ColorType]}` ``. When a project augments `HoneyColors` with
concrete key unions — portalui does — that collapses to a real union and the TS service completes
both `resolveColor('…')` and `colors.primary.`. So `HoneyColorCompletionContributor` registers with
`order="first"`, intercepts via `runRemainingContributors`, and decorates matching items with a
swatch instead of adding duplicates; it only adds entries TypeScript did not offer. Without the
augmentation each group is `Record<string, HoneyCssColor>`, TS offers nothing, and the plugin
supplies everything. It returns early unless the caret is in one of the two known positions, so it
does not slow down completion elsewhere.

**Bare paths in css text are not valid honey-style.** `resolveColor` only runs inside `${...}`;
nothing in `packages/react-hive/honey-style/src/css/` resolves a dotted path found in CSS text
(`isCssColorProperty` is exported but unused). They get a swatch and navigation, because reading an
existing one is useful, but they are deliberately never completed.

**A `GotoDeclarationHandler` that returns targets wins over normal resolution.** That is intended
here: TypeScript resolves `colors.primary.royalBlue` to the key type, and the value is more useful.
The handler returns null whenever the path is not in the palette, so ordinary navigation is
untouched.

**At-rule completion has to survive CSS injection.** WebStorm's styled-components support injects
CSS into the template, so the caret sits in an injected CSS file, not the host TS file - a
`language="JavaScript"` contributor never fires there. `HoneyAtRuleCompletionContributor` registers
for `language="any"` and guards instead: it bails unless the lookback text contains `@` and the
caret resolves (directly or through the injection host) to a `JSStringTemplateExpression`. Matching
is done on text before the caret rather than on PSI, because the injected CSS tree for an unknown
`@honey-*` rule is an error node.

**The at-rule list is built in; breakpoints are not.** At-rule names are the library's API surface
and are versioned with it, so they live in `HoneyAtRules.ALL`. Breakpoint keys are project configuration
and are read from `theme.breakpoints` by the indexer, exactly like colors. Adding a rule upstream means
adding a line to `ALL`, a `compile` case, and its cases in the documentation provider's `ruleDoc`,
`syntax`, `tail` and `compiledLine` switches.

**Completion rows show accepted arguments, nothing more.** An at-rule item carries its parameter
list as tail text, and a parameter item carries its category as type text - both are what you need
while choosing. What was removed is the stuff that made the row unreadable on one line: the rule's
expansion, and the resolved `min-width: 768px` plus a duplicate px value on every breakpoint. That
detail lives in quick documentation, which has room for it.

**One definition of "palette root", used everywhere.** 0.4.0 restricted palettes to a `colors`
*property* of a theme object in `paletteRootName`, but `collect` tested `declaredName` against
`PALETTE_ROOTS` directly and never called it - so the rule reached navigation and not indexing, and
the deprecated standalone `const colors` kept being offered. Both paths now go through
`paletteRootName`. Anything that decides what counts as theme data needs one helper, not two checks
that happen to agree.

**Hover docs show compiled output, so the port must track honey.** `HoneyAtRules.compileMedia` and
`compile` are a port of the transformers in `honey-style/src/css/` - `create-media-at-rule-transformer.ts`,
`at-rules/media-query.ts`, and the `transform-*-at-rule.ts` files - and `HoneyAtRuleCompileTest`
pins their behaviour case by case. The non-obvious parts, all taken from the source: the media type
is always emitted (`screen` by default); each breakpoint token is a separate query joined by `, `, an
OR rather than a range; without a breakpoint, media type and orientation are separate queries too;
no valid token drops the rule and its body; the direction comparison is case-sensitive; a bare-number
gap is multiplied by `spacings.base` and anything with a unit passes through. The feature keywords
(`MEDIA_KEYWORDS`: `dark`, `light`, `reduced-motion`, `hover`, `touch`) are checked after orientation and media
type, merge with the last one winning, are written after the orientation in honey's fixed order
(`MEDIA_FEATURE_ORDER`), and on their own make a single `screen` query. A line or column count is
`isPositiveInteger` - honey's `isPositiveIntegerParam` - and `@honey-grid` splits its arguments on
top-level commas only. `@honey-inline` / `@honey-stack` (`compileFlex`, `INLINE_KEYWORDS`,
`STACK_KEYWORDS`) port `parseFlexLayoutParams`: comma-separated keywords and a gap in any order, the
first non-keyword part is the gap, a bare word that is neither a keyword nor a CSS-wide value
(`normal`, `inherit`, …) is a misspelled keyword and is skipped, and the declarations come out in
honey's order (`align-items`, `justify-content`, `flex-wrap`, then `gap`). `@honey-size` (`compileSize`)
uses its sizes as written - honey's spacing pass leaves `width` and `height` alone - and gives no output
(`null`) where honey emits no size: none given, or a unitless one other than `0`. `VISUALLY_HIDDEN` shows `padding: 0px`, because honey's spacing pass runs
after the transformer. When honey changes a
transformer, change the port and the test together.

**Editor documentation needs the target API, not the legacy hook.** The first hover implementation
used `DocumentationProvider.getCustomDocumentationElement`, and hover showed nothing.
`HoneyAtRuleHoverIntegrationTest` found why: `IdeDocumentationTargetProvider.documentationTargets`,
the entry point both hover and Ctrl+Q use, never calls that hook - with it as the only registration,
a logging probe inside it printed nothing across a full run. Editor positions therefore go through
`HoneyAtRuleDocumentationTargetProvider` (the `platform.backend.documentation.targetProvider` EP).
The legacy provider stays for completion items, which it does still serve.

**Integration tests boot a real IDE.** `testFramework(TestFrameworkType.Platform)` runs
`BasePlatformTestCase` tests headlessly against the local WebStorm - the first run takes several
seconds. Prefer them for anything that depends on how the platform routes a request: that is what
the unit tests missed several times in this plugin's history. The light fixture does not inject CSS
into templates even with styled-components loaded, so injected-position behaviour is still
unobserved; the target provider converts an injected position to the host first to keep that case
on the tested path.

**Popup width comes from the definition block.** Measured, not assumed: the popup calls
`DocumentationEditorPane.getPreferredWidth()`, which takes the definition's width, clamped to
300-900px (`DocumentationHtmlUtil`), and body text only nudges it up from 300px in proportion to its
length - reaching 500px at about 1000 characters. Code blocks and section tables in the body are not
measured at all. A short doc therefore sat at ~322px. Every rule's definition is two lines - the rule
as written, then `→` and what it compiles to - which is the most useful thing to show first and
puts the popup at 440-610px. `HoneyAtRuleDocWidthTest` measures this with the platform's own pane
and fails if a rule drops back towards the floor. There is no plugin API or registry key for the
width; a user can still drag the Ctrl+Q popup wider, up to 900px. The cap cuts the other way too: the definition is a `<pre>`, so a line wider than 900px scrolls
sideways instead of wrapping. `wrapDeclarations` breaks a long declaration list after a `;`
(`@honey-visually-hidden` was 1242px), and `testNoDefinitionIsWiderThanThePopupCap` checks every rule.

**An interpolation is described, never evaluated.** `@honey-if (${disabled})` is decided when the
style is built, but `isTruthyCondition` treats any non-empty text as truthy, so evaluating
`${disabled}` would always report the block as kept. `compiledLine` says "decided at runtime"
instead. `argsAfter` skips over `${...}` with brace counting, so the brace in `${` is not taken for
the start of the rule's block.

**Hover must not replace JS documentation.** `getCustomDocumentationElement` is consulted for every
position, so `inCssText` accepts only a template's string part or the injected CSS, and rejects a
leaf whose nearest `JSExpression` is anything other than the template - otherwise hovering
`isActive` in `@honey-if (${isActive})` would show at-rule docs instead of the variable's type.
Parameters are resolved within their rule (`paramDoc(rule, param)`), so `block` is only explained
inside `@honey-center`.

**Quick documentation for items with no PSI.** At-rule completion items are plain strings, so
there is nothing for the documentation system to resolve. `HoneyAtRuleDocumentationProvider`
implements `getDocumentationElementForLookupItem` and returns a `FakePsiElement` carrying the key,
which `generateDoc` then renders - the same approach as the platform's live template documentation.
It registers through the language-independent `documentationProvider` EP, not
`lang.documentationProvider`, because the caret may be in injected CSS.

**`up`/`down` map to raw min-width/max-width.** honey-style emits the breakpoint value unchanged for
both directions - there is no `- 0.02px` adjustment, unlike Bootstrap-style systems - and an omitted
direction means `up`. `HoneyAtRulesTest` pins this so the documentation cannot drift from
`create-media-at-rule-transformer.ts`.

**JSX props are XML PSI, not JS literals.** `$backgroundColor="accent.mediumGold"` parses to an
`XmlAttributeValue`, so the `JSLiteralExpression` branches never saw it. `HoneyColorPaths` handles
it as a third form, keyed on the leaf starting at the unquoted range so one prop yields one swatch.
Both the swatch and completion are gated on the configured color props, defaulting to
`HoneyStyleSettings.DEFAULT_COLOR_PROPS` which mirrors honey-style's `CSS_COLOR_PROPERTIES`:
`honey-layout/src/helpers/helpers.ts` calls `resolveColor` only for those, so a path on any other
prop reaches CSS verbatim. Matching on "name contains color" would wrongly bless `$caretColor` and
`$floodColor`. It is configurable rather than fixed because a project can wrap honey-layout with
props of its own; an empty list falls back to the defaults, so the field cannot be left in a state
where nothing resolves.

**Literal CSS colors are valid in some positions, not all.** `Reference.allowsCssColor` marks the
places honey accepts a raw color as well as a path: a honey-layout color prop, and a color function
argument (`resolveColor` splits on `.` and returns the input unchanged when there is none). Plain
string literals elsewhere still require a dotted path, otherwise every `'red'` in the project would
get a swatch. Where the value is literal, `setColorTo` writes a hex instead of snapping to the
nearest token - the author chose not to use a token.

**Only `resolveColor` is honey-style API.** `getColor` and `getContrastColor` are portalui's own
helpers on the deprecated `colors` / `colors2` theme objects, not exports of the library, so they
are not defaults. The list lives in settings (`DEFAULT_COLOR_FUNCTIONS`) because projects wrap
`resolveColor`, and an empty list falls back to the default.

**Reference anchoring.** `HoneyColorPaths` accepts a dotted chain only when it is anchored on
`colors` / `palette` / `theme`, or when it is a bare two-segment `group.name`. Without
that rule, ordinary property access would be decorated.

**The CSS name table is complete, and complete on purpose.** `CssColorParser` holds all 148 CSS
named colors in a text block, generated from the `color-name` package rather than typed by hand. An
abbreviated list fails silently on whatever it omits - the original 42-entry version did not know
`royalblue`, which is exactly the name that made WebStorm's own swatch look like a duplicate of
ours. Project-specific names belong in settings (`customColors`), which take precedence, so the
standard table never needs editing.

## Conventions

- `-Xlint:all` is on and the build is warning-free; keep it that way rather than suppressing.
  Notably `JSReferenceExpression.getReferencedName()` is deprecated - use `getReferenceName()`
  from `JSReferenceItem`.
- Clamping uses `Math.clamp` (Java 21+), not `Math.max`/`Math.min` pairs.
- The one `@SuppressWarnings` is `serial` on the `FakePsiElement` subclass: platform PSI base
  classes are incidentally `Serializable` and PSI is never serialized.

- No inline `//` commentary in method bodies. Class-level Javadoc is the API documentation;
  non-obvious rationale belongs in this file.
- Unit tests cover the pure logic only (`CssColorParser`, `HoneyPalette`, the template sub-path
  matcher) and run as plain JUnit without booting an IDE fixture. Anything touching PSI is verified
  by compilation and by `runIde`.
