package model;

import java.util.random.RandomGenerator;

public class RandomDelayGenerator implements DelayGenerator {

    private final RandomGenerator random;
    private final int minDelay;
    private final int maxDelay;

    public RandomDelayGenerator(
            RandomGenerator random,
            int minDelay,
            int maxDelay
    ) {
        if (minDelay < 1 || maxDelay < minDelay) {
            throw new IllegalArgumentException("Invalid delay range");
        }

        this.random = random;
        this.minDelay = minDelay;
        this.maxDelay = maxDelay;
    }

    @Override
    public int generateDelay() {
        return random.nextInt(minDelay, maxDelay + 1);
    }
}
