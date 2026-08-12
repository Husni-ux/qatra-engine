package io.github.qatra.web.locators.advisor;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import io.github.qatra.web.locators.LocatorCandidate;
import io.github.qatra.web.locators.LocatorQualityAdvisor;
import io.github.qatra.web.locators.LocatorRiskLevel;
import io.github.qatra.web.locators.QatraLocator;
import io.github.qatra.web.locators.healing.arabic.ArabicActionDictionary;
import org.openqa.selenium.By;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Development-time bridge used by the qatra-generate-test skill to execute QATRA's
 * real proactive locator advisor against a proposed QatraLocator chain.
 *
 * <p>The bridge ships with qatra-web so coding agents and repository tooling can execute
 * the same advisor logic that QATRA uses at runtime instead of reimplementing its heuristics.
 * It accepts a constrained JSON representation of a proposed builder chain and never evaluates
 * arbitrary Java source.</p>
 */
public final class QatraGenerateTestAdvisorBridge {

    public static final String SPEC_PROPERTY = "qatra.locator.advisor.spec";
    public static final String OUTPUT_PROPERTY = "qatra.locator.advisor.output";
    public static final String DEFAULT_OUTPUT = "target/qatra-reports/locators/generate-test-advisor.json";

    private static final Set<String> WEAK_PRIMARY_CODES = Set.of(
            "ABSOLUTE_XPATH",
            "INDEX_BASED_SELECTOR",
            "GENERATED_FRAMEWORK_TOKEN",
            "CLASS_ONLY",
            "TEXT_ONLY",
            "DYNAMIC_ID",
            "NO_BUSINESS_SIGNAL"
    );

    private static final Set<String> RECOGNIZED_BUILDER_METHODS = Set.of(
            "named",
            "expectedRole",
            "role",
            "expectedText",
            "expectedArabicText",
            "expectedAction",
            "expectedAccessibleName",
            "accessibleName",
            "semanticArabicAction",
            "fallbackArabicAction",
            "fallbackArabicActionContains",
            "fallbackArabicLabel",
            "expectedArabicAction",
            "fallback",
            "fallbackCss",
            "fallbackXpath",
            "fallbackDataTestId",
            "fallbackAriaLabel",
            "fallbackAccessibleName",
            "fallbackRole",
            "fallbackRoleAndAccessibleName",
            "fallbackPlaceholder",
            "fallbackLabelText",
            "fallbackArabicDropdown",
            "fallbackArabicInputLabel",
            "fallbackArabicDatePicker",
            "fallbackArabicModalText",
            "fallbackArabicToastText",
            "fallbackArabicTableText",
            "fallbackText",
            "fallbackContainsText",
            "build"
    );

    private static final ObjectMapper MAPPER = new ObjectMapper()
            .enable(SerializationFeature.INDENT_OUTPUT);

    public static void main(String[] args) throws Exception {
        if (args.length == 0 || args.length > 2) {
            throw new IllegalArgumentException(
                    "Usage: QatraGenerateTestAdvisorBridge <locator-spec.json> [output.json]");
        }
        Path output = analyze(
                Path.of(args[0]),
                args.length == 2 ? Path.of(args[1]) : Path.of(DEFAULT_OUTPUT)
        );
        System.out.println("QATRA_GENERATE_TEST_ADVISOR_RESULT=" + output.toAbsolutePath());
    }

    /**
     * Unique QatraLocator.Builder method names understood by the bridge.
     * The contract test compares this set with the real public Builder API so drift fails loudly.
     */
    public static Set<String> recognizedBuilderMethods() {
        return RECOGNIZED_BUILDER_METHODS;
    }

    public static Path analyze(Path specPath, Path outputPath) throws IOException {
        AdvisorSpec spec = MAPPER.readValue(specPath.toFile(), AdvisorSpec.class);
        Map<String, Object> result = analyze(spec);

        Path parent = outputPath.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        MAPPER.writeValue(outputPath.toFile(), result);
        return outputPath;
    }

    public static Map<String, Object> analyze(AdvisorSpec spec) {
        QatraLocator locator = buildLocator(spec);
        LocatorAdvisorReport report = LocatorQualityAdvisor.analyzeProactively(locator);

        List<String> issueCodes = report.issues().stream()
                .map(LocatorQualityIssue::code)
                .distinct()
                .toList();

        boolean hasDurableSignal = locator.candidates().stream()
                .anyMatch(QatraGenerateTestAdvisorBridge::hasDurableSignal);
        boolean weakPrimary = issueCodes.stream().anyMatch(WEAK_PRIMARY_CODES::contains);
        boolean weakFallback = issueCodes.contains("WEAK_FALLBACK");
        boolean requiresLocatorRewrite = weakPrimary
                || weakFallback
                || report.riskLevel() == LocatorRiskLevel.HIGH
                || report.riskLevel() == LocatorRiskLevel.CRITICAL;
        boolean needsStableDataTestId = weakPrimary && !hasDurableSignal;

        List<String> actionItems = new ArrayList<>();
        if (needsStableDataTestId) {
            actionItems.add("NEEDS STABLE data-testid — no durable id/test/accessibility/component signal exists in the proposed chain.");
            actionItems.add("Do not silently generate a brittle XPath. Leave the generated TODO comment until application source exposes a stable signal.");
        } else if (weakPrimary && hasDurableSignal) {
            actionItems.add("Promote the strongest durable candidate to primary instead of keeping a weak primary locator.");
        }
        if (weakFallback) {
            actionItems.add("Remove or replace the weak fallback before generation; fallbacks must remain semantic and low-risk.");
        }
        if (actionItems.isEmpty()) {
            actionItems.add("No blocking locator-quality action item.");
        }

        String todoComment = needsStableDataTestId
                ? "// TODO: NEEDS STABLE data-testid — Locator Quality Advisor found only weak locator evidence.\n" +
                "// Suggested stable locator: " + report.suggestedStableLocator()
                : "";

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("name", report.name());
        result.put("primaryLocator", String.valueOf(report.primaryLocator()));
        result.put("score", report.score());
        result.put("riskLevel", report.riskLevel().name());
        result.put("issueCodes", issueCodes);
        result.put("issues", issueMaps(report.issues()));
        result.put("strengths", report.strengths());
        result.put("recommendations", report.recommendations());
        result.put("candidateNotes", report.candidateNotes());
        result.put("suggestedStableLocator", report.suggestedStableLocator());
        result.put("hasDurableSignal", hasDurableSignal);
        result.put("requiresLocatorRewrite", requiresLocatorRewrite);
        result.put("needsStableDataTestId", needsStableDataTestId);
        result.put("actionItems", actionItems);
        result.put("todoComment", todoComment);
        return result;
    }

    public static QatraLocator buildLocator(AdvisorSpec spec) {
        if (spec == null || spec.primary() == null) {
            throw new IllegalArgumentException("Locator advisor spec requires a primary locator.");
        }

        List<BuilderOperation> operations = spec.operations() == null ? List.of() : spec.operations();
        rejectRedundantSemanticFallbacks(operations);

        QatraLocator.Builder builder = QatraLocator.primary(toBy(spec.primary()));
        for (BuilderOperation operation : operations) {
            apply(builder, operation);
        }
        return builder.build();
    }

    private static void apply(QatraLocator.Builder builder, BuilderOperation operation) {
        if (operation == null || operation.method() == null || operation.method().isBlank()) {
            throw new IllegalArgumentException("Each locator advisor operation requires a QatraLocator.Builder method name.");
        }
        List<String> args = operation.args() == null ? List.of() : operation.args();

        switch (operation.method()) {
            case "named" -> builder.named(arg(args, 0, operation.method()));
            case "expectedRole" -> builder.expectedRole(arg(args, 0, operation.method()));
            case "role" -> builder.role(arg(args, 0, operation.method()));
            case "expectedText" -> builder.expectedText(arg(args, 0, operation.method()));
            case "expectedArabicText" -> builder.expectedArabicText(arg(args, 0, operation.method()));
            case "expectedAction" -> builder.expectedAction(arg(args, 0, operation.method()));
            case "expectedAccessibleName" -> builder.expectedAccessibleName(arg(args, 0, operation.method()));
            case "accessibleName" -> builder.accessibleName(arg(args, 0, operation.method()));
            case "semanticArabicAction" -> builder.semanticArabicAction(arg(args, 0, operation.method()));
            case "fallbackArabicAction" -> builder.fallbackArabicAction(arg(args, 0, operation.method()));
            case "fallbackArabicActionContains" -> builder.fallbackArabicActionContains(arg(args, 0, operation.method()));
            case "fallbackArabicLabel" -> builder.fallbackArabicLabel(arg(args, 0, operation.method()));
            case "expectedArabicAction" -> builder.expectedArabicAction(arg(args, 0, operation.method()));
            case "fallback" -> applyGenericFallback(builder, operation, args);
            case "fallbackCss" -> builder.fallbackCss(arg(args, 0, operation.method()));
            case "fallbackXpath" -> builder.fallbackXpath(arg(args, 0, operation.method()));
            case "fallbackDataTestId" -> builder.fallbackDataTestId(arg(args, 0, operation.method()));
            case "fallbackAriaLabel" -> builder.fallbackAriaLabel(arg(args, 0, operation.method()));
            case "fallbackAccessibleName" -> builder.fallbackAccessibleName(arg(args, 0, operation.method()));
            case "fallbackRole" -> builder.fallbackRole(arg(args, 0, operation.method()));
            case "fallbackRoleAndAccessibleName" -> builder.fallbackRoleAndAccessibleName(
                    arg(args, 0, operation.method()), arg(args, 1, operation.method()));
            case "fallbackPlaceholder" -> builder.fallbackPlaceholder(arg(args, 0, operation.method()));
            case "fallbackLabelText" -> builder.fallbackLabelText(arg(args, 0, operation.method()));
            case "fallbackArabicDropdown" -> builder.fallbackArabicDropdown(arg(args, 0, operation.method()));
            case "fallbackArabicInputLabel" -> builder.fallbackArabicInputLabel(arg(args, 0, operation.method()));
            case "fallbackArabicDatePicker" -> builder.fallbackArabicDatePicker(arg(args, 0, operation.method()));
            case "fallbackArabicModalText" -> builder.fallbackArabicModalText(arg(args, 0, operation.method()));
            case "fallbackArabicToastText" -> builder.fallbackArabicToastText(arg(args, 0, operation.method()));
            case "fallbackArabicTableText" -> builder.fallbackArabicTableText(arg(args, 0, operation.method()));
            case "fallbackText" -> builder.fallbackText(arg(args, 0, operation.method()));
            case "fallbackContainsText" -> builder.fallbackContainsText(arg(args, 0, operation.method()));
            case "build" -> throw new IllegalArgumentException(
                    "Do not include build() in the advisor spec; the bridge builds the locator after all operations are applied.");
            default -> throw new IllegalArgumentException(
                    "Unsupported QatraLocator.Builder method in advisor spec: " + operation.method());
        }
    }

    private static void applyGenericFallback(QatraLocator.Builder builder,
                                             BuilderOperation operation,
                                             List<String> args) {
        if (operation.locator() == null) {
            throw new IllegalArgumentException("fallback requires a nested locator object.");
        }
        By locator = toBy(operation.locator());
        if (args.isEmpty()) {
            builder.fallback(locator);
            return;
        }
        if (args.size() == 1) {
            builder.fallback(args.get(0), locator);
            return;
        }
        throw new IllegalArgumentException(
                "fallback accepts zero args for fallback(By) or one source arg for fallback(String, By).");
    }

    private static By toBy(LocatorRef locator) {
        if (locator.type() == null || locator.type().isBlank()) {
            throw new IllegalArgumentException("Locator type must not be blank.");
        }
        String value = locator.value();
        if (value == null) {
            throw new IllegalArgumentException("Locator value must not be null.");
        }

        return switch (locator.type().trim().toLowerCase(Locale.ROOT)) {
            case "id" -> By.id(value);
            case "css", "cssselector" -> By.cssSelector(value);
            case "xpath" -> By.xpath(value);
            case "name" -> By.name(value);
            case "classname", "class" -> By.className(value);
            case "tagname", "tag" -> By.tagName(value);
            case "linktext" -> By.linkText(value);
            case "partiallinktext" -> By.partialLinkText(value);
            default -> throw new IllegalArgumentException("Unsupported Selenium locator type: " + locator.type());
        };
    }

    private static String arg(List<String> args, int index, String method) {
        if (args.size() <= index) {
            throw new IllegalArgumentException(method + " is missing argument " + (index + 1) + ".");
        }
        return args.get(index);
    }

    private static void rejectRedundantSemanticFallbacks(List<BuilderOperation> operations) {
        Set<String> semanticActions = new LinkedHashSet<>();
        Set<String> explicitExact = new LinkedHashSet<>();
        Set<String> explicitContains = new LinkedHashSet<>();

        for (BuilderOperation operation : operations) {
            if (operation == null || operation.method() == null) {
                continue;
            }
            List<String> args = operation.args() == null ? List.of() : operation.args();
            if (args.isEmpty()) {
                continue;
            }
            String action = ArabicActionDictionary.normalizeAction(args.get(0));
            switch (operation.method()) {
                case "semanticArabicAction", "expectedArabicAction" -> semanticActions.add(action);
                case "fallbackArabicAction" -> explicitExact.add(action);
                case "fallbackArabicActionContains" -> explicitContains.add(action);
                default -> {
                    // Not an Arabic semantic-action operation.
                }
            }
        }

        for (String action : semanticActions) {
            if (explicitExact.contains(action) || explicitContains.contains(action)) {
                throw new IllegalArgumentException(
                        "Redundant Arabic semantic fallback for action '" + action + "': " +
                                "semanticArabicAction/expectedArabicAction already installs exact and contains fallbacks.");
            }
        }
    }

    private static boolean hasDurableSignal(LocatorCandidate candidate) {
        String raw = String.valueOf(candidate.locator()).toLowerCase(Locale.ROOT);
        String source = candidate.source() == null ? "" : candidate.source().toLowerCase(Locale.ROOT);

        if (raw.contains("data-testid") || raw.contains("data-test") || raw.contains("data-qa")) {
            return true;
        }
        if (raw.contains("by.id:") && !looksDynamicId(raw)) {
            return true;
        }
        if (raw.contains("by.name:")) {
            return true;
        }
        if (source.contains("data-testid")
                || source.contains("aria-label")
                || source.contains("accessibility role + accessible-name")
                || source.contains("accessibility accessible-name")
                || source.contains("accessibility placeholder")
                || source.contains("accessibility label text")
                || source.contains("component arabic")
                || source.contains("arabic nearby label")) {
            return true;
        }

        // Text/semantic-action helpers may internally mention aria-label/role in their XPath,
        // but their business evidence is still localized text. Do not accidentally promote
        // those implementation details into a durable accessibility signal.
        if (source.contains("arabic semantic action")
                || source.contains("visible text")
                || source.contains("partial text")) {
            return false;
        }

        return raw.contains("aria-label")
                || raw.contains("placeholder")
                || raw.contains("role=")
                || raw.contains("[name=");
    }

    private static boolean looksDynamicId(String lower) {
        return lower.matches(".*(id[:=][^ ]*(\\d{4,}|[a-f0-9]{8,}|uuid|guid|generated|ember|react|select2|mat-)).*");
    }

    private static List<Map<String, Object>> issueMaps(List<LocatorQualityIssue> issues) {
        List<Map<String, Object>> values = new ArrayList<>();
        for (LocatorQualityIssue issue : issues) {
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("severity", issue.severity().name());
            value.put("code", issue.code());
            value.put("message", issue.message());
            value.put("impact", issue.impact());
            value.put("recommendation", issue.recommendation());
            values.add(value);
        }
        return values;
    }

    /**
     * JSON contract for one proposed QatraLocator chain. Operations are applied in order so
     * advisor candidate order matches the generated builder chain exactly.
     */
    public record AdvisorSpec(LocatorRef primary, List<BuilderOperation> operations) {
    }

    /** A Selenium By locator represented without evaluating arbitrary source code. */
    public record LocatorRef(String type, String value) {
    }

    /**
     * One verified QatraLocator.Builder operation. Use {@code locator} only for the overloaded
     * fallback(By) / fallback(String, By) methods; all other builder arguments go in {@code args}.
     */
    public record BuilderOperation(String method, List<String> args, LocatorRef locator) {
    }
}
