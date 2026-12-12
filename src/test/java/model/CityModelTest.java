package model;


import jason.environment.grid.Location;
import model.city.CityModel;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;


public class CityModelTest {


    @Test
    void shouldMoveTaxiEast_whenMoveEastIsCalled(){
        CityModel city = new CityModel(new Location(5, 5));



        city.moveTaxi(Direction.EAST);

        assertEquals(6, city.getTaxiLocation().x);
        assertEquals(5, city.getTaxiLocation().y);
    }
    @Test
    void shouldNotMoveTaxiEast_whenTaxiIsAtTheEdgeOfTheGrid(){
        Location taxiLocation = new Location(9, 5);
        CityModel city = new CityModel(taxiLocation);




        boolean moved = city.moveTaxi(Direction.EAST);

        assertFalse(moved);
        assertEquals(9, taxiLocation.x);
        assertEquals(5, taxiLocation.y);
    }
    @Test
    void shouldMoveTaxiWest_whenMoveWestIsCalled(){
        CityModel city = new CityModel(new Location(5, 5));

        city.moveTaxi(Direction.WEST);

        assertEquals(4, city.getTaxiLocation().x);
        assertEquals(5, city.getTaxiLocation().y);
    }
    @Test
    void shouldMoveTaxiNorth_whenMoveNorthIsCalled(){
        CityModel city = new CityModel(new Location(5, 5));

        city.moveTaxi(Direction.NORTH);

        assertEquals(5, city.getTaxiLocation().x);
        assertEquals(4, city.getTaxiLocation().y);
    }
    @Test
    void shouldMoveTaxiSouth_whenMoveSouthIsCalled(){
        CityModel city = new CityModel(new Location(5, 5));

        city.moveTaxi(Direction.SOUTH);

        assertEquals(5, city.getTaxiLocation().x);
        assertEquals(6, city.getTaxiLocation().y);
    }
    @Test
    void shouldNotMoveTaxiSouth_whenTaxiIsAtTheEdgeOfTheGrid(){
        Location taxiLocation = new Location(5, 0);
        CityModel city = new CityModel(taxiLocation);

        boolean moved = city.moveTaxi(Direction.SOUTH);

        assertFalse(moved);
        assertEquals(5, taxiLocation.x);
        assertEquals(0, taxiLocation.y);
    }
    @Test
    void shouldNotMoveTaxiNorth_whenTaxiIsAtTheEdgeOfTheGrid(){
        Location taxiLocation = new Location(5, 9);
        CityModel city = new CityModel(taxiLocation);

        boolean moved = city.moveTaxi(Direction.NORTH);

        assertFalse(moved);
        assertEquals(5, taxiLocation.x);
        assertEquals(9, taxiLocation.y);
    }
    @Test
    void shouldNotMoveTaxiWest_whenTaxiIsAtTheEdgeOfTheGrid(){
        Location taxiLocation = new Location(0, 5);
        CityModel city = new CityModel(taxiLocation);

        boolean moved = city.moveTaxi(Direction.WEST);

        assertFalse(moved);
        assertEquals(0, taxiLocation.x);
        assertEquals(5, taxiLocation.y);
    }
    @Test
    void shouldThrowException_whenTaxiLocationIsOutsideGrid(){
        Location taxiLocation = new Location(12, 5);

        assertThrows(IllegalArgumentException.class, () -> new CityModel(taxiLocation));
    }



}
