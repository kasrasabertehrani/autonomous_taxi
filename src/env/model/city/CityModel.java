package model.city;


import jason.environment.grid.GridWorldModel;
import jason.environment.grid.Location;
import model.Direction;



public class CityModel extends GridWorldModel {

    private static final int WIDTH = 10;
    private static final int HEIGHT = 10;
    private static final int NUMBER_OF_TAXIS = 1;
    private static final int TAXI_ID = 0;


    public CityModel(Location initialLocation) {
        super(WIDTH, HEIGHT, NUMBER_OF_TAXIS);

        if (!inBounds(initialLocation)) {
            throw new IllegalArgumentException(
                    "Initial taxi location is outside city boundaries"
            );
        }

        setAgPos(TAXI_ID, initialLocation.x, initialLocation.y);

    }

    public boolean moveTaxi(Direction direction) {
        Location current = getAgPos(TAXI_ID);
        Location destination;

        switch (direction) {
            case EAST:
                destination = new Location(current.x + 1, current.y);
                break;
            case WEST:
                destination = new Location(current.x - 1, current.y);
                break;
            case NORTH:
                destination = new Location(current.x, current.y - 1);
                break;
            case SOUTH:
                destination = new Location(current.x, current.y + 1);
                break;
            default:
                return false;
        }
        if (!inBounds(destination)) {
            return false;
        }
        setAgPos(TAXI_ID, destination.x, destination.y);
        return true;
    }


    public boolean inBounds(Location location) {
        return inGrid(location);
    }


    public Location getTaxiLocation() {
        Location current = getAgPos(TAXI_ID);
        return new Location(current.x, current.y);
    }

}
