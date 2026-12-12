package model.request;

public record RequestId(String id) {


    public RequestId {
        if (id == null || id.isEmpty()) {
            throw new IllegalArgumentException("ID cannot be null or empty");
        }
        if(!id.startsWith("request-")) {
            throw new IllegalArgumentException("ID must start with 'request-'");
        }
    }

    public static void generateId(int id) {
        new RequestId("request-" + id);
    }
}
