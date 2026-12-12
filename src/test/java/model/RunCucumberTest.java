package model;

import org.junit.platform.suite.api.*;

@Suite
@IncludeEngines("cucumber")
@SelectClasspathResource("features")
@ConfigurationParameter(
        key = "cucumber.glue",
        value = "model"
)
@ConfigurationParameter(
        key = "cucumber.plugin",
        value = "pretty, html:build/reports/cucumber/report.html"
)

public class RunCucumberTest {
}
