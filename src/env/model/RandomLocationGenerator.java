package model;

import java.util.random.RandomGenerator;
import jason.environment.grid.Location;

public class RandomLocationGenerator implements LocationGenerator {

    private final RandomGenerator random;
    private final int x;
    private final int y;

    public RandomLocationGenerator(
            RandomGenerator random,
            int x,
            int y)
    {
        this.random = random;
        this.x = x;
        this.y = y;
    }

    @Override
    public Location generateLocation() {
        return new Location(
                random.nextInt(x),
                random.nextInt(y)
        );
    }
}
