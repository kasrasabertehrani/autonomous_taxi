package model.request;

import org.junit.jupiter.api.Test;

public class IdGeneratorTest {

    @Test
    void shouldGenerateUniqueIds() {
        IdGenerator idGenerator = new IdGenerator();
        int id1 = idGenerator.generateId();
        int id2 = idGenerator.generateId();
        int id3 = idGenerator.generateId();

        assert id1 != id2;
        assert id2 != id3;
        assert id1 != id3;
    }
}
