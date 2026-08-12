---
name: qatra-generate-test
description: Generate a dry-run plan for QATRA Java tests and Page Objects from application source code. Infers page structure, proposes QatraLocator strategies using the real qatra-web API with Arabic/RTL-aware fallbacks, surfaces edge cases, evaluates locator quality when tooling permits, and infers existing QATRA environment profiles. Phase 4.y.1 is planning-only and does not write test or Page Object source files.
---

# qatra-generate-test — Phase 4.y.1

Use this skill when the user wants QATRA tests or Page Objects generated from application source code and the current implementation phase is **4.y.1**.

This phase is a **dry-run planner only**. Analyze the repository deeply and produce a concrete generation plan, but do **not** create or modify Page Object classes, test classes, application source, locator attributes, or QATRA configuration files.

## Operating principles

- QATRA is deterministic-first, Arabic-first, RTL-aware, and explainable. Preserve those properties in every proposed locator and scenario.
- Read the target application source and the repository's existing QATRA tests/configuration before proposing anything.
- Match the repository's actual test framework, package structure, naming conventions, browser setup, Page Object style, and environment configuration. Do not introduce a new convention when an existing one is discoverable.
- Never invent a QATRA API. Use only the real `QatraLocator` methods documented in this skill unless the target repository contains a newer compatible API that you verify directly from source.
- Do not silently fall back to brittle XPath. If no stable or semantic signal exists, surface a developer action item such as **needs stable `data-testid`**.
- Treat edge cases as candidates for user selection, not as automatically approved test scope.
- Stop after the proposed plan. Phase 4.y.2 is responsible for actual Page Object and test generation.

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

The real facade exposes:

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

### Advisor execution rule

If the current tooling context can compile or otherwise execute the relevant QATRA Java code safely, run `analyzeProactively(...)` against the proposed locator or full locator chain and include the actual score/risk/issues in the plan.

If the current tooling context **cannot execute** `analyzeProactively(...)`, do not invent a score or pretend the advisor ran. Instead:

1. State explicitly in Step 3 that proactive advisor execution was unavailable in the current tooling context.
2. Evaluate the proposed locator by reasoning from the advisor's verified issue vocabulary and rules above.
3. Label those findings as **advisor-rule inference**, not an executed `LocatorAdvisorReport`.
4. Surface dev action items such as **needs stable `data-testid`** when the known rules indicate fragility.

The absence of an execution bridge is not a reason to bypass locator-quality analysis.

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

# Step 3 — Propose the dry-run generation plan

Present a plan **before writing any test/Page Object code**. In Phase 4.y.1, this is the final step.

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

Do not create the file in 4.y.1.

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

If an element lacks stable evidence, state it visibly, for example:

```text
NEEDS STABLE data-testid — source exposes only localized text and a positional DOM relationship.
Recommended dev attribute: data-testid="cancel-request"
```

A recommended test id is a developer action item, not permission to modify application source in 4.y.1.

## 4. Locator Quality Advisor status

Use exactly one of these modes:

### Executed

If `LocatorQualityAdvisor.analyzeProactively(...)` was actually executed, report:

- score;
- risk level;
- issue codes;
- recommendations;
- suggested stable locator where relevant.

### Advisor-rule inference only

If it could not be executed in the current tooling context, say so explicitly, for example:

```text
LocatorQualityAdvisor execution: unavailable in the current tooling context.
Assessment below is inferred from QATRA's verified proactive issue vocabulary; no score is claimed.
```

Then list applicable known issue codes/rules such as `TEXT_ONLY`, `DYNAMIC_ID`, `INDEX_BASED_SELECTOR`, `NO_BUSINESS_SIGNAL`, or `WEAK_FALLBACK` without fabricating a numeric score.

## 5. Proposed test scenarios

Separate:

- Core requested scenario(s).
- Arabic/RTL variants.
- Edge-case candidates.

For each candidate, state why the source suggests it and leave it selectable in/out for the user.

## 6. Environment/config inference

Summarize Step 2, including the `qatra.config.env-overrides` gate and whether environment-variable participation is enabled.

## 7. Developer action items

List source changes that would improve testability, such as:

- add stable `data-testid`;
- add/repair `aria-label`;
- associate `<label>` correctly;
- expose stable semantic role/name;
- avoid generated-only selectors.

Do not make those changes in Phase 4.y.1.

## 8. Generation readiness

End with one of:

- **READY FOR 4.y.2** — enough stable information exists to generate after user review.
- **READY WITH ACTION ITEMS** — generation is possible, but specified locators remain weaker than desired.
- **BLOCKED FOR SAFE GENERATION** — critical elements lack sufficient source-backed locator/config/test-framework information.

Do not claim files were generated or validation was run in Phase 4.y.1.

---

# Phase 4.y.1 hard stop

After presenting Step 3:

- Do not write Page Object files.
- Do not write test classes.
- Do not modify application markup to add test ids.
- Do not modify QATRA configuration.
- Do not claim compile/test validation has succeeded.

Actual source generation, manual review enforcement, and compile/locator validation belong to later phases, beginning with Phase 4.y.2.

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
