package org.example.stride.service.impl;

import lombok.RequiredArgsConstructor;
import org.example.stride.model.entity.RunnerProfile;
import org.example.stride.model.entity.Workout;
import org.example.stride.model.enums.Status;
import org.example.stride.model.enums.Type;
import org.example.stride.repository.WorkoutRepository;
import org.example.stride.service.TrainingPlanService;
import org.example.stride.service.WorkoutAdjustmentService;
import org.example.stride.service.session.CurrentUserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class WorkoutAdjustmentServiceImpl implements WorkoutAdjustmentService {

    private static final double MIN_ADJUSTED_KM = 2.0;
    private static final double RECOVERY_PACE_FACTOR = 1.15;
    private static final double EASY_PACE_FACTOR = 1.05;

    private final WorkoutRepository workoutRepository;
    private final TrainingPlanService trainingPlanService;
    private final CurrentUserService currentUserService;

    @Override
    @Transactional
    public String downgradeWorkout(Long workoutId, double newDistanceKm, String newType, String reason) {
        Workout workout = getOwnedActiveWorkout(workoutId);
        RunnerProfile profile = getCurrentProfile();

        Type targetType = "RECOVERY".equalsIgnoreCase(newType) ? Type.RECOVERY : Type.EASY;
        double paceFactor = targetType == Type.RECOVERY ? RECOVERY_PACE_FACTOR : EASY_PACE_FACTOR;
        double targetPace = profile.getAveragePaceSeconds() * paceFactor;
        double safeDistance = Math.max(MIN_ADJUSTED_KM, Math.round(newDistanceKm * 10.0) / 10.0);

        workout.setType(targetType);
        workout.setDistance(safeDistance);
        workout.setDurationSeconds((int) Math.round(safeDistance * targetPace));
        workout.setIntensity(targetType == Type.RECOVERY ? 2 : 3);
        workout.setDescription(String.format(
                Locale.ROOT,
                "Adjusted to %s (%.1f km) by STRIDE Coach.%s",
                targetType,
                safeDistance,
                reason != null && !reason.isBlank() ? " Reason: " + reason : ""
        ));

        workoutRepository.save(workout);
        return String.format(Locale.ROOT,
                "Workout ID %d on %s has been adjusted to %s (%.1f km).",
                workout.getId(), workout.getDate(), targetType, safeDistance);
    }

    @Override
    @Transactional
    public String skipWorkout(Long workoutId, String reason) {
        Workout workout = getOwnedActiveWorkout(workoutId);
        workout.setStatus(Status.INACTIVE);
        workout.setDescription("Skipped by STRIDE Coach." +
                (reason != null && !reason.isBlank() ? " Reason: " + reason : ""));

        workoutRepository.save(workout);
        return String.format("Workout ID %d on %s has been skipped. Rest and recover!",
                workout.getId(), workout.getDate());
    }

    @Override
    @Transactional
    public String rescheduleWorkout(Long workoutId, LocalDate newDate) {
        if (newDate == null || newDate.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Cannot move a workout to a past date.");
        }

        Workout workout = getOwnedActiveWorkout(workoutId);
        workout.setDate(newDate);
        workoutRepository.save(workout);

        return String.format("Workout ID %d has been moved to %s.", workout.getId(), newDate);
    }

    @Override
    public void recalculatePlan() {
        trainingPlanService.generateNewWeeks();
    }

    private Workout getOwnedActiveWorkout(Long workoutId) {
        RunnerProfile profile = getCurrentProfile();

        Workout workout = workoutRepository.findById(workoutId)
                .orElseThrow(() -> new IllegalArgumentException("Workout not found with ID: " + workoutId));

        Long ownerId = workout.getTrainingWeek().getTrainingPlan().getGoal().getRunnerProfile().getId();
        if (!ownerId.equals(profile.getId())) {
            throw new IllegalArgumentException("You cannot modify another user's workout.");
        }

        if (workout.getStatus() != Status.ACTIVE) {
            throw new IllegalStateException("Only ACTIVE workouts can be modified.");
        }

        return workout;
    }

    private RunnerProfile getCurrentProfile() {
        RunnerProfile profile = currentUserService.getCurrentUser().getRunnerProfile();
        if (profile == null) {
            throw new IllegalStateException("Runner profile not found.");
        }
        return profile;
    }
}