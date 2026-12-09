package org.example.stride.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.stride.model.entity.RunnerProfile;
import org.example.stride.model.entity.User;
import org.example.stride.model.entity.Workout;
import org.example.stride.model.enums.Status;
import org.example.stride.model.enums.Type;
import org.example.stride.repository.RunRepository;
import org.example.stride.repository.WorkoutReminderRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Locale;

@Slf4j
@Component
@RequiredArgsConstructor
public class WorkoutReminderScheduler {

    private final WorkoutReminderRepository workoutRepository;
    private final RunRepository runRepository;
    private final PushNotificationService pushService;

    @Scheduled(cron = "${stride.push.reminder-cron:0 0 8 * * *}", zone = "${stride.push.zone:Europe/Sofia}")
    @Transactional
    public void sendTodaysWorkoutReminders() {
        if (!pushService.isEnabled()) {
            return;
        }

        LocalDate today = LocalDate.now();

        for (Workout workout : workoutRepository.findAllByDateAndStatus(today, Status.ACTIVE)) {
            RunnerProfile profile = workout.getTrainingWeek().getTrainingPlan().getGoal().getRunnerProfile();
            User user = profile.getUser();

            if (!pushService.hasSubscription(user)) {
                continue;
            }

            boolean alreadyRanToday = runRepository
                    .findAllByRunnerProfileAndDateAfter(profile, today.minusDays(1)).stream()
                    .anyMatch(run -> run.getDate().equals(today));

            if (alreadyRanToday) {
                continue;
            }

            String title = String.format(Locale.ROOT, "Today: %s, %.1f km", label(workout.getType()), workout.getDistance());
            pushService.sendToUser(user, title, workout.getDescription(), "/pages/dashboard.html");
        }
    }

    private static String label(Type type) {
        return switch (type) {
            case EASY -> "Easy run";
            case LONG_RUN -> "Long run";
            case TEMPO -> "Tempo run";
            case INTERVAL -> "Intervals";
            case RECOVERY -> "Recovery run";
            case RACE -> "Race day";
        };
    }
}