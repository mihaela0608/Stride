package org.example.stride.web;

import lombok.RequiredArgsConstructor;
import org.example.stride.model.dto.StatisticsDto;
import org.example.stride.service.impl.StatisticsServiceImpl;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequiredArgsConstructor
@RequestMapping("/api/statistics")
public class StatisticsController {

    private final StatisticsServiceImpl statisticsService;

    @GetMapping
    public ResponseEntity<StatisticsDto> getStatistics(){
        return ResponseEntity.ok(statisticsService.getStatistics());
    }
}
