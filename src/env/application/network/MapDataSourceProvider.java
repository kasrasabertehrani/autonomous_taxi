package application.network;

import model.network.MapData;

import java.io.IOException;

public interface MapDataSourceProvider {
    MapData load() throws IOException;
}
