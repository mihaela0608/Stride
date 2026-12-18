package org.example.stride.model.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class StatisticsDto {

    private long totalRuns;

    private double totalDistance;

    private long totalDurationSeconds;

    private double averagePace;

    private double longestRun;

    private long runsThisMonth;

    private double distanceThisMonth;

    private double totalElevationGain;

    private Double averageHeartRate;
}