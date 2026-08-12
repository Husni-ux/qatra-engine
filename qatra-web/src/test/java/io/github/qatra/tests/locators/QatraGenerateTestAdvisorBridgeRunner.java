package io.github.qatra.tests.locators;

import io.github.qatra.web.locators.advisor.QatraGenerateTestAdvisorBridge;
import org.testng.Assert;
import org.testng.annotations.Test;

import java.nio.file.Path;

/**
 * Explicit Maven/TestNG entry point for the qatra-generate-test advisor bridge.
 *
 * <p>The class name intentionally does not end with {@code Test}, so it is not part of
 * normal suite discovery. Invoke it explicitly with {@code -Dtest=QatraGenerateTestAdvisorBridgeRunner}.</p>
 */
public final class QatraGenerateTestAdvisorBridgeRunner {

    @Test
    public void analyzeLocatorSpecFromSystemProperties() throws Exception {
        String specValue = System.getProperty(QatraGenerateTestAdvisorBridge.SPEC_PROPERTY);
        Assert.assertNotNull(specValue,
                "Missing -D" + QatraGenerateTestAdvisorBridge.SPEC_PROPERTY + "=<path-to-locator-spec.json>");
        Assert.assertFalse(specValue.isBlank(),
                "-D" + QatraGenerateTestAdvisorBridge.SPEC_PROPERTY + " must not be blank.");

        String outputValue = System.getProperty(
                QatraGenerateTestAdvisorBridge.OUTPUT_PROPERTY,
                QatraGenerateTestAdvisorBridge.DEFAULT_OUTPUT
        );
        Path output = QatraGenerateTestAdvisorBridge.analyze(Path.of(specValue), Path.of(outputValue));
        System.out.println("QATRA_GENERATE_TEST_ADVISOR_RESULT=" + output.toAbsolutePath());
    }
}
