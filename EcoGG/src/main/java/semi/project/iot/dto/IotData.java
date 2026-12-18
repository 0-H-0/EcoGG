package semi.project.iot.dto;

import java.math.BigDecimal;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class IotData {
    private String deviceId;
    private String eventId;
    private String category;
    private BigDecimal carbonAmount;
}
