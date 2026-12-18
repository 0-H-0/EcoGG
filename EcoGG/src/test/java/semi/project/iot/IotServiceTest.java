package semi.project.iot;

import java.io.InputStream;
import java.math.BigDecimal;
import java.util.Map;

import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import semi.project.iot.dto.IotData;
import semi.project.iot.mapper.IotMapper;
import semi.project.iot.service.IotService;
import static org.junit.jupiter.api.Assertions.*;

class IotServiceTest {
    private static class TestMapper implements IotMapper {
        private final Map<String, String> saved = new java.util.HashMap<>();
        public int insert(IotData data) {
            return saved.putIfAbsent(data.getEventId(), data.getCategory()) == null ? 1 : 0;
        }
        public String findCategory(IotData data) { return saved.get(data.getEventId()); }
        public java.util.List<CategoryTotal> totals() { return java.util.List.of(); }
    }

    private final TestMapper mapper = new TestMapper();
    private final IotService service = new IotService(mapper);

    private IotData event(String category) {
        IotData data = new IotData();
        data.setDeviceId("RASPBERRY_PI_01");
        data.setEventId("550e8400-e29b-41d4-a716-446655440000");
        data.setCategory(category);
        data.setCarbonAmount(BigDecimal.TEN);
        return data;
    }

    @Test
    void serverCalculatesAmount() {
        Map.of("CAR", "0.63", "ENERGY", "0.48", "ACTION", "0.24").forEach((category, value) -> {
            IotData data = event(category);
            data.setEventId(category + "-1");
            service.receive(data);
            assertEquals(new BigDecimal(value), data.getCarbonAmount());
        });
    }

    @Test
    void duplicateMustMatchCategory() {
        service.receive(event("CAR"));
        service.receive(event("CAR"));
        assertEquals(1, mapper.saved.size());
        assertEquals(409, assertThrows(ResponseStatusException.class,
                () -> service.receive(event("ENERGY"))).getStatusCode().value());
    }

    @Test
    void rejectsInvalidInputBeforeInsert() {
        IotData data = event("CAR");
        data.setEventId("");
        assertThrows(ResponseStatusException.class, () -> service.receive(data));
        assertEquals(400, assertThrows(ResponseStatusException.class,
                () -> service.receive(event("OTHER"))).getStatusCode().value());
        assertTrue(mapper.saved.isEmpty());
    }

    @Test
    void loadsMapper() throws Exception {
        Configuration config = new Configuration();
        String path = "mappers/iot-mapper.xml";
        try (InputStream in = getClass().getClassLoader().getResourceAsStream(path)) {
            new XMLMapperBuilder(in, config, path, config.getSqlFragments()).parse();
        }
        for (String name : new String[]{"insert", "findCategory", "totals"}) {
            assertTrue(config.hasStatement(IotMapper.class.getName() + "." + name));
        }
    }
}
