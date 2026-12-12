package model.request;

public class IdGenerator {
    private int nextId = 1;

    public int generateId() {
        return nextId++;
    }
}
