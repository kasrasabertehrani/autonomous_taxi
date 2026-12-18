package application.network;

import model.city.MapData;

import java.io.IOException;

public interface MapDataSourceProvider {
    MapData load() throws IOException;
}
