package controller;



import jason.JasonException;
import jason.infra.local.LocalEnvironment;
import jason.infra.local.RunLocalMAS;

public class JasonTestRunner extends RunLocalMAS {

    private final TaxiEnvironment environment;

    public JasonTestRunner(TaxiEnvironment environment) {
        this.environment = environment;
    }

    @Override
    protected void createEnvironment() throws JasonException {

        env = new LocalEnvironment(null, this);

        env.setUserEnvironment(environment);

        environment.setEnvironmentInfraTier(env);
    }
}
