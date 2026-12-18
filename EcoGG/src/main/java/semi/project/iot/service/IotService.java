package semi.project.iot.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import semi.project.iot.dto.IotData;
import semi.project.iot.mapper.IotMapper;

@Service
@RequiredArgsConstructor
public class IotService {
    private final IotMapper mapper;
    private static final Pattern EVENT_ID = Pattern.compile("[a-zA-Z0-9_-]{1,64}");
    // 시연용 환산값(kg CO₂e). 장치에서 보내는 감축량은 사용하지 않는다.
    private static final Map<String, BigDecimal> AMOUNTS = Map.of(
            "ENERGY", new BigDecimal("0.48"),
            "CAR", new BigDecimal("0.63"),
            "ACTION", new BigDecimal("0.24"));

    @Transactional
    public void receive(IotData data) {
        if (!"RASPBERRY_PI_01".equals(data.getDeviceId()) || data.getEventId() == null
                || !EVENT_ID.matcher(data.getEventId()).matches()
                || data.getCategory() == null || !AMOUNTS.containsKey(data.getCategory())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid IoT event");
        }
        data.setCarbonAmount(AMOUNTS.get(data.getCategory()));
        // 같은 장치의 동일 이벤트 재전송은 성공으로 처리한다.
        if (mapper.insert(data) == 0 && !data.getCategory().equals(mapper.findCategory(data))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Event category changed");
        }
    }

    public List<IotMapper.CategoryTotal> totals() {
        return mapper.totals();
    }
}
