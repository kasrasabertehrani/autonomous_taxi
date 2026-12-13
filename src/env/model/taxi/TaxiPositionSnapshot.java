package model.taxi;

import java.util.Optional;

public record TaxiPositionSnapshot(
        long currentNodeId,
        Optional<Movement> activeMovement
) {}
