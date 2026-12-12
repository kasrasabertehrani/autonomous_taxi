package model;



import jason.environment.grid.GridWorldView;
import model.city.CityModel;

import java.awt.Color;
import java.awt.Graphics;

public class CityView extends GridWorldView {

    public CityView(CityModel model) {
        super(model, "Autonomous Taxi Simulation", 700);
    }

    @Override
    public void drawAgent(
            Graphics g,
            int x,
            int y,
            Color color,
            int id
    ) {
        super.drawAgent(g, x, y, Color.YELLOW, id);
    }
}
