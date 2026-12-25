package org.example.stride.service;

import java.time.LocalDate;

public interface WorkoutAdjustmentService {

    String downgradeWorkout(Long workoutId, double newDistanceKm, String newType, String reason);

    String skipWorkout(Long workoutId, String reason);

    String rescheduleWorkout(Long workoutId, LocalDate newDate);

    void recalculatePlan();
}