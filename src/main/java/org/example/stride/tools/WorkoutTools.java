package org.example.stride.tools;

import lombok.RequiredArgsConstructor;
import org.example.stride.model.dto.WorkoutsViewDto;
import org.example.stride.model.enums.Status;
import org.example.stride.service.TrainingPlanService;
import org.example.stride.service.WorkoutAdjustmentService;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

@Component
@RequiredArgsConstructor
public class WorkoutTools {

    private final TrainingPlanService trainingPlanService;
    private final WorkoutAdjustmentService workoutAdjustmentService;

    public record ModifyWorkoutRequest(
            @ToolParam(description = "ID of the workout to modify. Always get the ID first using getUpcomingWorkouts.") Long workoutId,
            @ToolParam(description = "Reason for the change (e.g. knee pain, fatigue, busy schedule)", required = false) String reason
    ) {}

    public record DowngradeWorkoutRequest(
            @ToolParam(description = "ID of the workout to downgrade. Always get the ID first using getUpcomingWorkouts.") Long workoutId,
            @ToolParam(description = "New reduced distance in kilometers (e.g. 3.0 or 4.0)") double newDistanceKm,
            @ToolParam(description = "New easy type: RECOVERY or EASY") String newType,
            @ToolParam(description = "Short explanation why the workout was adjusted", required = false) String reason
    ) {}

    public record RescheduleWorkoutRequest(
            @ToolParam(description = "ID of the workout to move. Always get the ID first using getUpcomingWorkouts.") Long workoutId,
            @ToolParam(description = "New date in YYYY-MM-DD format") String newDate
    ) {}

    @Tool(description = "Get all upcoming ACTIVE workouts from the runner's current training plan, including their IDs, dates, types, and distances.")
    public String getUpcomingWorkouts() {
        try {
            LocalDate today = LocalDate.now();
            List<WorkoutsViewDto> workouts = trainingPlanService.getAllWorkouts().stream()
                    .filter(w -> w.getStatus() == Status.ACTIVE && !w.getDate().isBefore(today))
                    .sorted(Comparator.comparing(WorkoutsViewDto::getDate))
                    .toList();

            if (workouts.isEmpty()) {
                return "No upcoming active workouts found.";
            }

            StringBuilder sb = new StringBuilder("Upcoming active workouts:\n");
            for (WorkoutsViewDto w : workouts) {
                sb.append(String.format(
                        Locale.ROOT,
                        "- ID: %d | Date: %s | Type: %s | Distance: %.1f km | Intensity: %d/10 | %s%n",
                        w.getId(),
                        w.getDate(),
                        w.getType(),
                        w.getDistance(),
                        w.getIntensity(),
                        w.getDescription() != null ? w.getDescription() : ""
                ));
            }
            return sb.toString();
        } catch (RuntimeException e) {
            return "Error loading workouts: " + e.getMessage();
        }
    }

    @Tool(description = "Downgrade a hard workout (e.g. INTERVAL, TEMPO, LONG_RUN) to an easier RECOVERY or EASY run due to fatigue, soreness, or minor pain.")
    public String downgradeWorkout(DowngradeWorkoutRequest req) {
        try {
            return workoutAdjustmentService.downgradeWorkout(
                    req.workoutId(), req.newDistanceKm(), req.newType(), req.reason()
            );
        } catch (RuntimeException e) {
            return "Error adjusting workout: " + e.getMessage();
        }
    }

    @Tool(description = "Cancel/skip an upcoming workout due to injury, illness, or rest needed.")
    public String skipWorkout(ModifyWorkoutRequest req) {
        try {
            return workoutAdjustmentService.skipWorkout(req.workoutId(), req.reason());
        } catch (RuntimeException e) {
            return "Error skipping workout: " + e.getMessage();
        }
    }

    @Tool(description = "Move an upcoming active workout to a different date.")
    public String rescheduleWorkout(RescheduleWorkoutRequest req) {
        try {
            return workoutAdjustmentService.rescheduleWorkout(
                    req.workoutId(), LocalDate.parse(req.newDate())
            );
        } catch (RuntimeException e) {
            return "Error rescheduling workout: " + e.getMessage();
        }
    }

    @Tool(description = "Recalculate and regenerate the next 2-week adaptive training window based on recent runs and fatigue.")
    public String regenerateNextWindow() {
        try {
            workoutAdjustmentService.recalculatePlan();
            return "Training plan window has been recalculated and updated.";
        } catch (RuntimeException e) {
            return "Error regenerating plan: " + e.getMessage();
        }
    }
}