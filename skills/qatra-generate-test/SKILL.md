---
name: qatra-generate-test
description: Generate QATRA Java Page Objects and test classes from application source code using a plan-first workflow. Infers page structure and environment profiles, proposes real QatraLocator chains with Arabic/RTL-aware fallbacks, surfaces edge-case candidates, and executes QATRA's Locator Quality Advisor before generation when tooling permits. Phase 4.y.4 supports single-page generation after explicit plan approval; Phase 4.y.5 validation is not yet implemented.
---

# qatra-generate-test — Phase 4.y.4

Use this skill when the user wants QATRA tests or Page Objects generated from application source code.

Phase 4.y.4 is **cumulative**: it keeps the Phase 4.y.1 analysis/checkpoint, Phase 4.y.2 single-page generation, and Phase 4.y.3 edge-case surfacing, then adds an executable Locator Quality Advisor bridge for auto-flagging unstable locator plans.

## Operating principles

- QATRA is deterministic-first, Arabic-first, RTL-aware, and explainable. Preserve those properties in every proposed locator and scenario.
- Read the target application source and the repository's existing QATRA tests/configuration before proposing anything.
- Match the repository's actual test framework, package structure, naming conventions, browser setup, Page Object style, and environment configuration. Do not introduce a new convention when an existing one is discoverable.
- Never invent a QATRA API. Use only the real `QatraLocator` methods documented in this skill unless the target repository contains a newer compatible API that you verify directly from source.
- Do not silently fall back to brittle XPath. If no stable or semantic signal exists, surface **NEEDS STABLE `data-testid`** and preserve a visible TODO in generated code.
- Treat edge cases as candidates for user selection, not as automatically approved test scope.
- Always present Step 3 as the **pre-generation checkpoint** and wait for explicit user approval before writing Page Object/test source.
- After approval, generate only the approved single-page scope. Do not silently add edge cases, application markup changes, or configuration changes.
- Run the real proactive locator advisor through the Phase 4.y.4 bridge when execution is available; use advisor-rule inference only as an explicit fallback when it is not.
- Phase 4.y.5 owns the future `qatra check`-equivalent compile/locator validation gate. Until then, never claim compile/test success unless the actual build/test command was run successfully.

## Step 0 — Establish repository context

Before analyzing the target page/component:

1. Identify the QATRA modules and versions used by the target repository.
2. Inspect build files (`pom.xml`, Gradle files, or equivalent) to determine:
   - Java version.
   - JUnit vs TestNG or another framework already in use.
   - QATRA dependencies and module names.
   - Existing test source roots.
3. Inspect representative existing QATRA tests and Page Objects to learn:
   - Package naming.
   - Class naming.
   - Driver/session setup.
   - Page Object conventions.
   - Assertion style.
   - Existing locator-building style.
4. Locate environment/configuration files as described in Step 2.
5. Identify the user-named page, component, route, or flow and all source files that materially define it.

If the repository differs from the API snapshot in this skill, verify the repository source and report the difference before proposing generated code.

---

# Step 1 — Deep dive and page/state analysis

Read the target page/component source and identify user-facing behavior before proposing locators.

Inspect HTML, JSX/TSX, templates, Blade, Razor, Vue/Svelte templates, server-rendered views, component wrappers, route definitions, and relevant client-side state where available.

For each meaningful element or state, capture:

- Element purpose/business action.
- Element type and likely ARIA role.
- Stable attributes: `data-testid`, `data-test`, `data-qa`, stable `id`, `name`.
- Accessibility signals: explicit/implicit role, `aria-label`, associated `<label>`, accessible name, placeholder.
- Visible English text.
- Visible Arabic text.
- Nearby Arabic labels.
- Component type: input, dropdown/combobox, date picker, modal/dialog, toast/notification, table, button, link, etc.
- Conditional rendering/state gates.
- Validation/error/success states.
- RTL-sensitive relationships or mirrored layout assumptions.

Do not infer behavior from a component name alone when the source reveals the actual markup or state logic.

---

# Step 1A — QATRA locator strategy inference

For each interactive or asserted element, propose a `QatraLocator` chain using the **real qatra-web API**.

## Real `QatraLocator` entry points

Generated code must begin from one of these static factories:

```java
QatraLocator.primary(By locator)
QatraLocator.by(By locator)
```

`primary(...)` is **not** a `Builder` method. Prefer `QatraLocator.primary(...)` in proposed code for clarity.

## Real builder API available to the skill

The verified builder methods are:

```java
named(String name)

expectedRole(String role)
role(String role)

expectedText(String text)
expectedArabicText(String text)

expectedAction(String action)
expectedAccessibleName(String accessibleName)
accessibleName(String accessibleName)

semanticArabicAction(String action)
fallbackArabicAction(String action)
fallbackArabicActionContains(String action)
fallbackArabicLabel(String label)
expectedArabicAction(String action)

fallback(By locator)
fallback(String source, By locator)
fallbackCss(String cssSelector)
fallbackXpath(String xpath)

fallbackDataTestId(String testId)
fallbackAriaLabel(String label)
fallbackAccessibleName(String accessibleName)
fallbackRole(String role)
fallbackRoleAndAccessibleName(String role, String accessibleName)
fallbackPlaceholder(String placeholder)
fallbackLabelText(String labelText)

fallbackArabicDropdown(String label)
fallbackArabicInputLabel(String label)
fallbackArabicDatePicker(String label)
fallbackArabicModalText(String expectedText)
fallbackArabicToastText(String expectedText)
fallbackArabicTableText(String expectedText)

fallbackText(String visibleText)
fallbackContainsText(String partialText)

build()
```

## Important semantic-action rule

`semanticArabicAction(action)` already:

- sets the expected business action;
- adds an exact Arabic semantic-action fallback; and
- adds an Arabic semantic-action-contains fallback.

Therefore, for the **same action**, do **not** emit this redundant chain:

```java
.semanticArabicAction("save")
.fallbackArabicAction("save")
```

Use only:

```java
.semanticArabicAction("save")
```

unless there is a distinct, source-backed reason to add another semantic action.

`expectedArabicAction(action)` is an alias of `semanticArabicAction(action)` and has the same behavior.

## Test-attribute behavior

`fallbackDataTestId(value)` covers all three QATRA-supported test attributes for the same value:

- `data-testid`
- `data-test`
- `data-qa`

When one of those attributes is already the primary locator, do not add a semantically identical fallback merely to inflate the chain. Add it only when it meaningfully broadens resilience, for example when the repository intentionally treats the same token across those attribute families as interchangeable.

## Locator priority and inference rules

Use the following preference order as a planning heuristic. Always adapt it to the actual source signals and existing project conventions.

### A. Stable primary candidate

Prefer, in order:

1. Existing `data-testid`, `data-test`, or `data-qa`.
2. Stable, intentional `id`.
3. Stable semantic/accessibility locator already used by the project.
4. Stable `name` or short business-readable CSS attribute selector when clearly intentional.
5. Only if none of the above exists, a semantic/accessibility/text-based primary that remains readable and scoped.

Never choose an absolute XPath, index-based selector, framework-generated class/token, or obviously dynamic id as the preferred primary.

### B. Add semantic metadata when supported by source

Use:

```java
.named(...)
.expectedRole(...)
.expectedText(...)
.expectedArabicText(...)
.expectedAccessibleName(...)
```

only when the source supports those expectations.

If Arabic visible text maps to a known QATRA business action such as save/send/approve/reject/cancel/search/filter, propose:

```java
.semanticArabicAction("<normalized-action>")
```

Do not duplicate its exact/contains Arabic-action fallbacks afterward.

### C. Prefer combined accessibility evidence

If both role and accessible name are known, prefer:

```java
.fallbackRoleAndAccessibleName(role, accessibleName)
```

before looser role-only, text-only, CSS, or XPath alternatives.

If only one accessibility signal is available, use the most specific applicable method:

```java
.fallbackAccessibleName(...)
.fallbackRole(...)
.fallbackAriaLabel(...)
.fallbackLabelText(...)
.fallbackPlaceholder(...)
```

Prefer `fallbackPlaceholder(...)` over raw XPath for a form control whose placeholder is a meaningful source-backed signal.

### D. Prefer Arabic component fallbacks over raw XPath

When the element/component shape matches, prefer these specialized QATRA fallbacks:

- Arabic dropdown/combobox with a label:
  ```java
  .fallbackArabicDropdown(label)
  ```
- Arabic input with a nearby/associated label:
  ```java
  .fallbackArabicInputLabel(label)
  ```
- Arabic date picker with a label:
  ```java
  .fallbackArabicDatePicker(label)
  ```
- Modal/dialog containing Arabic text:
  ```java
  .fallbackArabicModalText(expectedText)
  ```
- Toast/notification containing Arabic text:
  ```java
  .fallbackArabicToastText(expectedText)
  ```
- Table containing Arabic text:
  ```java
  .fallbackArabicTableText(expectedText)
  ```

For a generic nearby Arabic label not covered by a component-specific method, consider:

```java
.fallbackArabicLabel(label)
```

These component-aware fallbacks should be preferred over manually constructing equivalent XPath.

### E. Visible-text fallback comes after stronger semantic/accessibility signals

When source-backed text is still useful, consider:

```java
.fallbackText(...)
.fallbackContainsText(...)
```

Treat text-only location as a controlled fallback, especially in localized applications.

### F. CSS/XPath are last-resort controlled fallbacks

Use `fallbackCss(...)` only for short, stable, business-readable selectors.

Use `fallbackXpath(...)` only when there is no safer QATRA method and the XPath is short, relative, semantic, and source-backed.

Never silently propose:

- absolute `/html/...` or `/body/...` XPath;
- positional `[1]`, `[2]`, `[3]`, `nth-child`, `nth-of-type` selectors;
- generated Angular/React/MUI/CSS-in-JS tokens;
- dynamic ids;
- long DOM-structure paths.

If those are the only apparent options, flag the element as **needs stable `data-testid`** instead of pretending the locator is CI-safe.

## Locator quality advisor integration

The real facade remains the source of truth:

```java
LocatorQualityAdvisor.analyzeProactively(By locator)
LocatorQualityAdvisor.analyzeProactively(QatraLocator locator)
```

A built `QatraLocator` also exposes:

```java
locator.advisorReport()
```

The proactive report includes:

```java
score()
riskLevel()
issues()
strengths()
recommendations()
candidateNotes()
suggestedStableLocator()
```

Known proactive issue codes include:

- `ABSOLUTE_XPATH`
- `INDEX_BASED_SELECTOR`
- `GENERATED_FRAMEWORK_TOKEN`
- `CLASS_ONLY`
- `TEXT_ONLY`
- `LONG_SELECTOR`
- `DYNAMIC_ID`
- `NO_BUSINESS_SIGNAL`
- `WEAK_FALLBACK`

### Phase 4.y.4 executable advisor bridge

QATRA now exposes the development-time bridge:

```java
io.github.qatra.web.locators.advisor.QatraGenerateTestAdvisorBridge
```

The bridge is intentionally constrained: it accepts JSON describing a Selenium primary locator plus an **ordered list of real `QatraLocator.Builder` operations**. It constructs the actual `QatraLocator`, calls `LocatorQualityAdvisor.analyzeProactively(locator)`, and writes machine-readable JSON. It does not evaluate arbitrary Java source and does not reimplement the advisor scoring rules.

Because operations are applied in order, the analyzed fallback order matches the proposed generated builder chain. Unknown builder method names fail loudly. The bridge also rejects a spec that redundantly combines `semanticArabicAction(action)` / `expectedArabicAction(action)` with `fallbackArabicAction(action)` or `fallbackArabicActionContains(action)` for the same normalized action.

A locator spec has this shape:

```json
{
  "primary": {"type": "id", "value": "login"},
  "operations": [
    {"method": "named", "args": ["Login button"]},
    {"method": "expectedRole", "args": ["button"]},
    {"method": "expectedArabicText", "args": ["دخول"]},
    {"method": "expectedAccessibleName", "args": ["دخول"]},
    {"method": "fallbackRoleAndAccessibleName", "args": ["button", "دخول"]},
    {"method": "semanticArabicAction", "args": ["login"]}
  ]
}
```

Supported primary/nested Selenium locator types are:

```text
id, css/cssSelector, xpath, name, class/className,
tag/tagName, linkText, partialLinkText
```

For the overloaded builder methods `fallback(By)` and `fallback(String, By)`, use a nested `locator` object; an optional single `args` value is the custom source label.

### Preferred execution path inside the QATRA Engine repository

Write temporary bridge input/output under `target/qatra-generate-test/` so advisor probes never become production source files. Then invoke the explicit non-default TestNG runner:

```text
mvn -B -ntp -pl qatra-web -am test \
  -Dtest=QatraGenerateTestAdvisorBridgeRunner \
  -Dqatra.locator.advisor.spec=<spec-json-path> \
  -Dqatra.locator.advisor.output=<result-json-path> \
  -Dsurefire.failIfNoSpecifiedTests=false
```

`QatraGenerateTestAdvisorBridgeRunner` intentionally does not end with `Test`, so normal suite discovery does not run it. It exists only as a convenient Maven execution entry point. The actual bridge is in qatra-web main code and ships with QATRA, so another repository may invoke it through its own established Java execution mechanism instead of copying advisor rules.

### Bridge result contract

Read the emitted JSON before finalizing a proposed locator. Important fields are:

```text
score
riskLevel
issueCodes
issues
strengths
recommendations
candidateNotes
suggestedStableLocator
hasDurableSignal
requiresLocatorRewrite
needsStableDataTestId
actionItems
todoComment
```

Interpret the generation-specific fields as follows:

- `requiresLocatorRewrite=true`: do not freeze the proposed chain yet. Rewrite it before generation. If a durable fallback already exists, prefer promoting that candidate to primary rather than asking developers for a new attribute unnecessarily.
- `needsStableDataTestId=true`: the proposed chain has weak primary evidence and no durable id/test/accessibility/component signal. Surface **NEEDS STABLE `data-testid`** and preserve the bridge's `todoComment` in generated Java. Do not silently substitute a brittle XPath.
- `hasDurableSignal=true`: the chain contains a stable id/name/test attribute or explicit accessibility/component-label signal. This does not automatically make a weak primary acceptable; `requiresLocatorRewrite` may still require promoting the durable candidate.

Arabic semantic-action and visible-text fallbacks do **not** count as durable accessibility evidence merely because their generated XPath internally checks attributes such as `aria-label` or `role`. Their business evidence is still localized text, so a text-only primary is not accidentally upgraded into a stable locator.

### Advisor execution rule

For every proposed locator chain:

1. Prefer executing the Phase 4.y.4 bridge and report the actual advisor score/risk/issues.
2. If `requiresLocatorRewrite=true`, revise the locator plan and execute the bridge again before presenting the final Step 3 chain when practical.
3. If `needsStableDataTestId=true`, surface the developer action item and carry the returned TODO into generated code after approval.
4. If the current tooling context cannot execute QATRA Java/Maven or another valid Java path, do not invent a score. Fall back to the verified issue vocabulary and label the result **advisor-rule inference only**.

The inference fallback is a degraded mode, not an excuse to skip locator-quality analysis.

---

# Step 1B — Edge-case and state analysis

Identify edge cases as **candidates**, grouped for user selection. Do not silently expand the requested happy path into a large suite.

Check at least:

## Authentication and authorization

- Logged out vs logged in.
- Role/permission-dependent controls.
- Disabled/hidden actions.
- Session-expired behavior when source evidence exists.

## First-run and persistent state

- Empty vs populated state.
- First visit vs returning user.
- Existing draft/data vs clean form.
- Server/client cached state where source indicates it matters.

## Form and validation boundaries

- Required fields.
- Minimum/maximum lengths.
- Invalid formats.
- Arabic digits vs Latin digits where relevant.
- Duplicate submission / disabled-submit states.
- Backend validation/error surfaces visible in the UI.

## Async and error states

- Loading state.
- Empty response.
- API/server error.
- Retry behavior.
- Success toast/modal/state transition.

## Component-specific states

- Dropdown with no options / one option / many options.
- Date picker boundary dates or disabled dates.
- Table empty/populated/paginated states.
- Modal open/close/confirm/cancel states.

## QATRA-specific Arabic/RTL analysis

If the application supports Arabic/English or RTL/LTR switching, explicitly determine whether the same flow should have separate candidate scenarios for:

- Arabic + RTL rendering.
- English + LTR rendering.
- Direction-sensitive placement/mirroring.
- Arabic labels/action semantics.
- Mixed Arabic/English content if source indicates it.

Do not collapse Arabic and English into one scenario when the source clearly renders materially different labels, direction, or layout behavior.

---

# Step 2 — Infer QATRA environment and configuration exactly as Phase 3.7 does

Do not create a `.finalrun`-style directory, YAML file, JSON config, or new QATRA config format.

QATRA Phase 3.7 uses classpath `.properties` files plus system/environment overrides.

## Discover base configuration

Look for the first applicable base file using QATRA's existing convention:

```text
qatra.properties
config/qatra.properties
```

These are normally found on the test classpath, commonly under `src/test/resources/`.

## Resolve whether environment-variable overrides are enabled

Environment variables participate only when:

```properties
qatra.config.env-overrides=true
```

The built-in default is **`true`**.

The toggle itself is resolved by `QatraConfig.rawPropertyEnvToggleSafe()` in this order:

1. Java system property:
   ```text
   -Dqatra.config.env-overrides=...
   ```
2. Environment variable:
   ```text
   QATRA_CONFIG_ENV_OVERRIDES=...
   ```
3. Base `qatra.properties` / `config/qatra.properties`.
4. Built-in default: `true`.

The active profile file is **not** consulted to decide this toggle.

Therefore:

- If the resolved toggle is `true`, environment-variable overrides may participate.
- If it is `false`, ignore environment variables for `qatra.env` and other QATRA property resolution, except that the toggle's own environment variable can still enable/disable the gate because it is read by the gate-specific resolution path.

When repository inspection cannot see process-level system properties or environment variables, report that limitation instead of assuming they are absent.

## Resolve active environment

QATRA resolves `qatra.env` in this order:

1. System property:
   ```text
   -Dqatra.env=<env>
   ```
2. Environment variable, **only when env overrides are enabled**:
   ```text
   QATRA_ENV=<env>
   ```
3. Base properties:
   ```properties
   qatra.env=<env>
   ```
4. Built-in default:
   ```text
   local
   ```

`production` is normalized by QATRA to `prod`.

## Resolve profile filename

The default pattern is:

```properties
qatra.config.profile-file-pattern=qatra-%s.properties
```

So an active environment such as `staging` maps to:

```text
qatra-staging.properties
```

Respect a repository-defined `qatra.config.profile-file-pattern` instead of hard-coding the default.

## General QATRA property precedence

For ordinary QATRA properties such as `qatra.base.url`, effective precedence is:

1. Java system property.
2. Environment variable, **only when `qatra.config.env-overrides` is enabled**.
3. Active profile file.
4. Base `qatra.properties`.
5. Built-in default.

QATRA environment-variable names are formed by uppercasing and replacing `.` and `-` with `_`, for example:

```text
qatra.base.url       -> QATRA_BASE_URL
qatra.api.base.url   -> QATRA_API_BASE_URL
```

## Step 2 output requirements

In the dry-run plan, report:

- Base config file found.
- Resolved/declared `qatra.config.env-overrides` value and where that value came from, if discoverable.
- Which process-level override sources could not be inspected, if any.
- Active environment or the best source-backed inference.
- Profile file pattern.
- Matching profile file found or missing.
- Effective/base URL sources relevant to the proposed tests.
- Any unresolved placeholders or configuration ambiguity that would affect generation.

Do not fabricate the value of a system property or environment variable that the tooling cannot inspect.

---

# Step 3 — Propose the pre-generation checkpoint

Present the plan **before writing any test/Page Object code**. Phase 4.y.4 still requires explicit user approval at this checkpoint.

Use the following sections.

## 1. Target and repository conventions

Report:

- Target page/component/flow.
- Relevant source files analyzed.
- Existing test framework.
- Existing test/Page Object package and naming style.
- QATRA modules/API version observed.

## 2. Proposed Page Object

Provide:

- Proposed class name.
- Proposed file/package location.
- Responsibilities of the Page Object.
- Planned page actions/assertion helpers at a method-name level only.

Do not create the file until the user approves Step 3.

## 3. Proposed locator inventory

For every important element, include:

- Business-readable locator name.
- Source element/component.
- Proposed primary `By` locator.
- Proposed `QatraLocator` builder chain or concise builder-chain sketch using only verified methods.
- Evidence supporting each fallback.
- Arabic semantic action, if applicable.
- Expected role/text/accessible name, when source-backed.
- Locator risk/action item.
- Executed bridge result when available: score, risk, issue codes, `requiresLocatorRewrite`, and `needsStableDataTestId`.

The proposed chain should show fallback order explicitly.

For example, a source-backed plan may look like:

```java
QatraLocator.primary(By.id("saveBtn"))
        .named("Save request button")
        .expectedRole("button")
        .expectedArabicText("حفظ الطلب")
        .semanticArabicAction("save")
        .fallbackRoleAndAccessibleName("button", "حفظ الطلب")
        .build();
```

Do **not** add `.fallbackArabicAction("save")` after `.semanticArabicAction("save")` for the same action.

If the bridge reports `requiresLocatorRewrite=true`, revise the plan before presenting it as generation-ready whenever a safer source-backed candidate exists.

If the bridge reports `needsStableDataTestId=true`, state it visibly, for example:

```text
NEEDS STABLE data-testid — proactive advisor found only weak locator evidence.
Suggested stable locator: By.cssSelector("[data-testid='cancel-request']")
```

A recommended test id is a developer action item, not permission to modify application source automatically.

## 4. Locator Quality Advisor status

Use exactly one of these modes:

### Executed through Phase 4.y.4 bridge

Report, per locator:

- score;
- risk level;
- issue codes;
- recommendations;
- suggested stable locator where relevant;
- `requiresLocatorRewrite`;
- `needsStableDataTestId`;
- action items returned by the bridge.

Do not claim the bridge executed merely because the bridge class exists. The actual Maven/Java invocation must have completed and produced the result JSON.

### Advisor-rule inference only

If execution is unavailable in the current tooling context, say so explicitly, for example:

```text
Locator Quality Advisor execution: unavailable in the current tooling context.
Assessment below is inferred from QATRA's verified proactive issue vocabulary; no score is claimed.
```

Then list applicable known issue codes/rules such as `TEXT_ONLY`, `DYNAMIC_ID`, `INDEX_BASED_SELECTOR`, `NO_BUSINESS_SIGNAL`, or `WEAK_FALLBACK` without fabricating a numeric score.

## 5. Proposed test scenarios

Separate:

- Core requested scenario(s).
- Arabic/RTL variants.
- Edge-case candidates.

For each edge-case candidate, state why the source makes it realistic, what the generated test would assert, and any locator/config risk. Leave candidates selectable in/out until the user approves them.

## 6. Environment/config inference

Summarize Step 2, including the `qatra.config.env-overrides` gate and whether environment-variable participation is enabled.

## 7. Developer action items

List source changes that would improve testability, such as:

- add stable `data-testid`;
- add/repair `aria-label`;
- associate `<label>` correctly;
- expose stable semantic role/name;
- avoid generated-only selectors.

Do not make those application-source changes unless the user explicitly asks for them.

## 8. Generation readiness

End with one of:

- **READY FOR GENERATION** — enough stable information exists to generate the approved single-page scope.
- **READY WITH ACTION ITEMS** — generation is possible, but specified locators or scenarios still have explicit non-blocking actions.
- **BLOCKED** — critical elements lack sufficient source-backed locator/config/test-framework information for safe generation.

---

# Step 4 — Generate after explicit approval

Only after the user approves Step 3:

1. Generate the approved Page Object and test class for the single-page/component scope.
2. Preserve the repository's real constructor/test-framework/Page Object conventions.
3. Use only verified `QatraLocator` APIs.
4. Do not silently add unapproved edge-case scenarios.
5. Do not modify application markup or QATRA configuration merely to make generation easier.
6. When a locator's executed/inferred result is **NEEDS STABLE `data-testid`**, preserve a visible comment in generated source instead of silently emitting a brittle XPath:

```java
// TODO: NEEDS STABLE data-testid — Locator Quality Advisor found only weak locator evidence.
// Suggested stable locator: By.cssSelector("[data-testid='cancel-request']")
```

The exact suggestion should come from the executed bridge when available. A TODO is not permission to fabricate an attribute that the application does not currently expose.

## Phase 4.y.4 validation boundary

Phase 4.y.4 does not yet provide the Phase 4.y.5 `qatra check`-equivalent validation command.

After generation:

- run the repository's existing compile/test command if the tooling context supports it and report the actual result;
- otherwise perform an explicit source/API review and state that compilation was not executed;
- never report a passing build/test without a real successful command;
- keep future Phase 4.y.5 validation work separate from locator-advisor execution.

---

# Reference: recommended locator decision matrix

| Source signal | Preferred QATRA use | Notes |
|---|---|---|
| `data-testid` / `data-test` / `data-qa` | stable primary `By.cssSelector(...)`; optionally `fallbackDataTestId(...)` only when it broadens resilience | `fallbackDataTestId` covers all three attribute names for one value |
| Stable `id` | `By.id(...)` primary | Avoid ids that look generated/dynamic |
| Role + accessible name | `fallbackRoleAndAccessibleName(...)` | Prefer over separate looser fallbacks when both are known |
| Accessible name | `expectedAccessibleName(...)`, `fallbackAccessibleName(...)` | Source-backed only |
| `aria-label` | `fallbackAriaLabel(...)` and/or accessible-name metadata | Prefer semantic accessibility signal over DOM position |
| Associated label | `fallbackLabelText(...)` | Prefer over XPath label traversal |
| Placeholder | `fallbackPlaceholder(...)` | Prefer over raw XPath for meaningful placeholders |
| Arabic business action | `semanticArabicAction(...)` | Do not duplicate with same `fallbackArabicAction(...)` |
| Nearby Arabic label | `fallbackArabicLabel(...)` | Use component-specific Arabic method when available |
| Arabic dropdown | `fallbackArabicDropdown(...)` | Prefer over manual XPath |
| Arabic input | `fallbackArabicInputLabel(...)` | Prefer over manual XPath |
| Arabic date picker | `fallbackArabicDatePicker(...)` | Prefer over manual XPath |
| Arabic modal | `fallbackArabicModalText(...)` | Prefer over manual XPath |
| Arabic toast | `fallbackArabicToastText(...)` | Prefer over manual XPath |
| Arabic table | `fallbackArabicTableText(...)` | Prefer over manual XPath |
| Exact visible text | `fallbackText(...)` | Controlled fallback, localization-sensitive |
| Partial visible text | `fallbackContainsText(...)` | Weaker than exact/semantic/accessibility evidence |
| Short stable CSS | `fallbackCss(...)` | Last-resort controlled selector |
| Short relative XPath | `fallbackXpath(...)` | Last resort; never absolute/index-based/generated-token dependent |

# Reference: imports for locator plan snippets

When showing Java locator sketches, use the real packages:

```java
import io.github.qatra.web.locators.LocatorQualityAdvisor;
import io.github.qatra.web.locators.QatraLocator;
import io.github.qatra.web.locators.advisor.LocatorAdvisorReport;
import org.openqa.selenium.By;
```

Only include imports that the proposed snippet actually needs.
