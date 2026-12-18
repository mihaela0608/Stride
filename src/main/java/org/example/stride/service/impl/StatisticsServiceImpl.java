package org.example.stride.service.impl;

import lombok.RequiredArgsConstructor;
import org.example.stride.model.dto.StatisticsDto;
import org.example.stride.model.entity.Run;
import org.example.stride.model.entity.RunnerProfile;
import org.example.stride.repository.RunRepository;
import org.example.stride.service.session.CurrentUserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.YearMonth;
import java.util.List;
import java.util.Objects;
import java.util.OptionalDouble;

@Service
@RequiredArgsConstructor
public class StatisticsServiceImpl {
    private final CurrentUserService currentUserService;
    private final RunRepository runRepository;

    @Transactional(readOnly = true)
    public StatisticsDto getStatistics() {
        RunnerProfile runnerProfile = getCurrentRunnerProfile();
        List<Run> runs = runRepository.findAllByRunnerProfile(runnerProfile);

        StatisticsDto statistics = new StatisticsDto();

        double totalDistance = runs.stream().mapToDouble(Run::getDistance).sum();
        long totalDuration = runs.stream().mapToLong(Run::getDuration).sum();

        statistics.setTotalRuns(runs.size());
        statistics.setTotalDistance(totalDistance);
        statistics.setTotalDurationSeconds(totalDuration);

        statistics.setAveragePace(totalDistance > 0 ? totalDuration / totalDistance : 0);

        statistics.setLongestRun(runs.stream().mapToDouble(Run::getDistance).max().orElse(0));

        YearMonth currentMonth = YearMonth.now();
        List<Run> monthRuns = runs.stream()
                .filter(run -> YearMonth.from(run.getDate()).equals(currentMonth))
                .toList();
        statistics.setRunsThisMonth(monthRuns.size());
        statistics.setDistanceThisMonth(monthRuns.stream().mapToDouble(Run::getDistance).sum());

        statistics.setTotalElevationGain(runs.stream()
                .map(Run::getElevationGain)
                .filter(Objects::nonNull)
                .mapToInt(Integer::intValue)
                .sum());

        OptionalDouble heartRate = runs.stream()
                .map(Run::getAverageHeartRate)
                .filter(hr -> hr != null && hr > 0)
                .mapToInt(Integer::intValue)
                .average();

        if (heartRate.isPresent()) {
            statistics.setAverageHeartRate(heartRate.getAsDouble());
        } else {
            statistics.setAverageHeartRate(null);
        }

        return statistics;
    }

    private RunnerProfile getCurrentRunnerProfile() {
        RunnerProfile profile = currentUserService.getCurrentUser().getRunnerProfile();

        if (profile == null) {
            throw new IllegalStateException("You need to have runner profile to know the statistics.");
        }

        return profile;
    }
}