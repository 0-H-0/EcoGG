package semi.project.iot.controller;

import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import lombok.RequiredArgsConstructor;
import semi.project.iot.dto.IotData;
import semi.project.iot.mapper.IotMapper;
import semi.project.iot.service.IotService;

@RestController
@RequestMapping("/api/iot")
@RequiredArgsConstructor
public class IotController {
    private final IotService service;

    @PostMapping(value = "/data", consumes = MediaType.APPLICATION_JSON_VALUE)
    public String receiveData(@RequestBody IotData data) {
        service.receive(data);
        return "SUCCESS";
    }

    @GetMapping("/summary")
    public List<IotMapper.CategoryTotal> summary() {
        return service.totals();
    }
}
