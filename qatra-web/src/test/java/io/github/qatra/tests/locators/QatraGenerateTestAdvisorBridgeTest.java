package io.github.qatra.tests.locators;

import io.github.qatra.web.locators.QatraLocator;
import io.github.qatra.web.locators.advisor.QatraGenerateTestAdvisorBridge;
import org.testng.Assert;
import org.testng.annotations.Test;

import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Contract tests for the qatra-generate-test locator advisor bridge.
 */
public class QatraGenerateTestAdvisorBridgeTest {

    @Test
    public void bridgeRecognizesEveryRealQatraLocatorBuilderMethodTest() {
        Set<String> actualBuilderMethods = Arrays.stream(QatraLocator.Builder.class.getDeclaredMethods())
                .filter(method -> Modifier.isPublic(method.getModifiers()))
                .map(method -> method.getName())
                .collect(Collectors.toSet());

        Assert.assertEquals(
                QatraGenerateTestAdvisorBridge.recognizedBuilderMethods(),
                actualBuilderMethods,
                "Advisor bridge must stay aligned with the real public QatraLocator.Builder API."
        );
    }

    @Test
    public void bridgeKeepsStableArabicLoginLocatorGenerationReadyTest() {
        Map<String, Object> result = QatraGenerateTestAdvisorBridge.analyze(
                new QatraGenerateTestAdvisorBridge.AdvisorSpec(
                        new QatraGenerateTestAdvisorBridge.LocatorRef("id", "login"),
                        List.of(
                                operation("named", "Login button"),
                                operation("expectedRole", "button"),
                                operation("expectedArabicText", "دخول"),
                                operation("expectedAccessibleName", "دخول"),
                                operation("fallbackRoleAndAccessibleName", "button", "دخول"),
                                operation("semanticArabicAction", "login")
                        )
                )
        );

        Assert.assertEquals(result.get("riskLevel"), "LOW");
        Assert.assertEquals(result.get("needsStableDataTestId"), Boolean.FALSE);
        Assert.assertEquals(result.get("requiresLocatorRewrite"), Boolean.FALSE);
        Assert.assertEquals(result.get("hasDurableSignal"), Boolean.TRUE);
    }

    @Test
    public void bridgeFlagsTextOnlyLocatorForStableDataTestIdTest() {
        Map<String, Object> result = QatraGenerateTestAdvisorBridge.analyze(
                new QatraGenerateTestAdvisorBridge.AdvisorSpec(
                        new QatraGenerateTestAdvisorBridge.LocatorRef(
                                "xpath", "//button[normalize-space(.)='إلغاء']"),
                        List.of(
                                operation("named", "Cancel request button"),
                                operation("expectedRole", "button"),
                                operation("expectedArabicText", "إلغاء"),
                                operation("semanticArabicAction", "cancel")
                        )
                )
        );

        Assert.assertEquals(result.get("needsStableDataTestId"), Boolean.TRUE);
        Assert.assertEquals(result.get("requiresLocatorRewrite"), Boolean.TRUE);
        Assert.assertTrue(stringList(result, "issueCodes").contains("TEXT_ONLY"));
        Assert.assertTrue(String.valueOf(result.get("todoComment")).contains("NEEDS STABLE data-testid"));
    }

    @Test
    public void bridgePromotesDurableFallbackInsteadOfDemandingNewTestIdTest() {
        Map<String, Object> result = QatraGenerateTestAdvisorBridge.analyze(
                new QatraGenerateTestAdvisorBridge.AdvisorSpec(
                        new QatraGenerateTestAdvisorBridge.LocatorRef(
                                "xpath", "/html/body/main/div[2]/button[1]"),
                        List.of(
                                operation("named", "Save request button"),
                                operation("fallbackDataTestId", "save-request")
                        )
                )
        );

        Assert.assertEquals(result.get("needsStableDataTestId"), Boolean.FALSE);
        Assert.assertEquals(result.get("requiresLocatorRewrite"), Boolean.TRUE);
        Assert.assertEquals(result.get("hasDurableSignal"), Boolean.TRUE);
        Assert.assertTrue(stringList(result, "actionItems").stream()
                .anyMatch(value -> value.contains("Promote the strongest durable candidate")));
    }

    @Test(expectedExceptions = IllegalArgumentException.class,
            expectedExceptionsMessageRegExp = ".*already installs exact and contains fallbacks.*")
    public void bridgeRejectsRedundantSemanticArabicFallbacksTest() {
        QatraGenerateTestAdvisorBridge.buildLocator(
                new QatraGenerateTestAdvisorBridge.AdvisorSpec(
                        new QatraGenerateTestAdvisorBridge.LocatorRef("id", "login"),
                        List.of(
                                operation("semanticArabicAction", "login"),
                                operation("fallbackArabicAction", "login")
                        )
                )
        );
    }

    private static QatraGenerateTestAdvisorBridge.BuilderOperation operation(String method, String... args) {
        return new QatraGenerateTestAdvisorBridge.BuilderOperation(method, List.of(args), null);
    }

    @SuppressWarnings("unchecked")
    private static List<String> stringList(Map<String, Object> result, String key) {
        return (List<String>) result.get(key);
    }
}
