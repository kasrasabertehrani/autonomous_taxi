package infrastructure.controller;

import jason.JasonException;
import jason.environment.Environment;
import jason.infra.local.LocalEnvironment;
import jason.infra.local.RunLocalMAS;

import java.time.Duration;

import static org.awaitility.Awaitility.await;

public class JasonTestRunner extends RunLocalMAS
        implements AutoCloseable {

    private final Environment environment;

    public JasonTestRunner(Environment environment) {
        this.environment = environment;
    }

    @Override
    protected void createEnvironment() throws JasonException {

        env = new LocalEnvironment(null, this);

        env.setUserEnvironment(environment);

        environment.setEnvironmentInfraTier(env);
    }

    @Override
    public void close() {

        finish(0, false, 0);

        await()
                .atMost(Duration.ofSeconds(10))
                .until(() -> !isRunningFinish.get());
    }
}