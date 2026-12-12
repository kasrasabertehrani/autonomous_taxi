package application;

import model.city.MapData;

import java.io.IOException;

public class MapLoader {

    private final MapDataSourceProvider dataSource;

    public MapLoader(MapDataSourceProvider dataSource) {
        this.dataSource = dataSource;
    }

    public MapData load() throws IOException {
        return dataSource.load();
    }
}
