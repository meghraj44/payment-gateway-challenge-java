package com.checkout.payment.gateway.acceptance;

import static io.cucumber.junit.platform.engine.Constants.GLUE_PROPERTY_NAME;
import static io.cucumber.junit.platform.engine.Constants.PLUGIN_PROPERTY_NAME;

import org.junit.platform.suite.api.ConfigurationParameter;
import org.junit.platform.suite.api.IncludeEngines;
import org.junit.platform.suite.api.SelectClasspathResource;
import org.junit.platform.suite.api.Suite;

/**
 * Runs the Gherkin scenarios in {@code src/test/resources/features} as part of
 * {@code ./gradlew test}. An HTML report is written to {@code build/reports/cucumber}.
 */
@Suite
@IncludeEngines("cucumber")
@SelectClasspathResource("features")
@ConfigurationParameter(key = GLUE_PROPERTY_NAME,
    value = "com.checkout.payment.gateway.acceptance")
@ConfigurationParameter(key = PLUGIN_PROPERTY_NAME,
    value = "summary, html:build/reports/cucumber/report.html")
class AcceptanceTestSuite {
}
