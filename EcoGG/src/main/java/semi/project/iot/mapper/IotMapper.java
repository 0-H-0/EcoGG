package semi.project.iot.mapper;

import org.apache.ibatis.annotations.Mapper;
import semi.project.iot.dto.IotData;
import java.math.BigDecimal;
import java.util.List;

@Mapper
public interface IotMapper {
    int insert(IotData data);
    String findCategory(IotData data);
    List<CategoryTotal> totals();

    record CategoryTotal(String category, long events, BigDecimal amount, BigDecimal latest) {}
}
