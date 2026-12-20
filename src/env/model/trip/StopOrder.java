package model.trip;


// Two same stops on the same trip is not allowed
public record StopOrder(long before, long after) {
    public StopOrder {
        if (before == after) {
            throw new IllegalArgumentException("A stop must not be ordered before itself");
        }
    }
}
