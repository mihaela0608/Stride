package org.example.stride.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.stride.model.dto.RunCreationDto;
import org.example.stride.model.dto.RunResponseDto;
import org.example.stride.model.dto.RunUpdateDto;
import org.example.stride.model.entity.Run;
import org.example.stride.model.entity.RunnerProfile;
import org.example.stride.model.entity.Workout;
import org.example.stride.model.enums.Status;
import org.example.stride.model.enums.Type;
import org.example.stride.repository.GoalRepository;
import org.example.stride.repository.RunRepository;
import org.example.stride.repository.WorkoutRepository;
import org.example.stride.service.RunService;
import org.example.stride.service.TrainingPlanService;
import org.example.stride.service.session.CurrentUserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class RunServiceImpl implements RunService {

    private static final int LINK_WINDOW_DAYS = 3;

    private final RunRepository runRepository;
    private final CurrentUserService currentUserService;
    private final WorkoutRepository workoutRepository;
    private final GoalRepository goalRepository;
    private final TrainingPlanService trainingPlanService;
    private final TransactionTemplate tx;


    @Override
    public void addRun(RunCreationDto dto) {
        RunnerProfile profile = getRunnerProfile();

        tx.executeWithoutResult(status -> {
            Run run = new Run();
            applyFields(run, dto.getDate(), dto.getDistance(), dto.getDuration(), dto.getRunType(),
                    dto.getPerceivedEffort(), dto.getAverageHeartRate(), dto.getElevationGain(), dto.getNotes());
            run.setRunnerProfile(profile);
            linkWorkout(run, dto.getWorkoutId(), profile);
            runRepository.save(run);
        });

        replanSafely(profile);
    }

    @Override
    public List<RunResponseDto> getAll() {
        return runRepository.findAllByRunnerProfile(getRunnerProfile()).stream()
                .map(this::toDto)
                .toList();
    }

    @Override
    public void updateRun(Long id, RunUpdateDto dto) {
        RunnerProfile profile = getRunnerProfile();

        tx.executeWithoutResult(status -> {
            Run run = runRepository.findByIdAndRunnerProfile(id, profile)
                    .orElseThrow(() -> new IllegalArgumentException("You can't change other users' runs."));

            applyFields(run, dto.getDate(), dto.getDistance(), dto.getDuration(), dto.getRunType(),
                    dto.getPerceivedEffort(), dto.getAverageHeartRate(), dto.getElevationGain(), dto.getNotes());
            linkWorkout(run, dto.getWorkoutId(), profile);
            runRepository.save(run);
        });

        replanSafely(profile);
    }

    @Override
    public void deleteRun(Long id) {
        RunnerProfile profile = getRunnerProfile();

        tx.executeWithoutResult(status -> {
            Run run = runRepository.findByIdAndRunnerProfile(id, profile)
                    .orElseThrow(() -> new IllegalArgumentException("You can't delete other users' runs."));

            releaseWorkout(run.getWorkout());
            runRepository.delete(run);
        });

        replanSafely(profile);
    }

    private RunResponseDto toDto(Run run) {
        RunResponseDto dto = new RunResponseDto();
        dto.setId(run.getId());
        dto.setDate(run.getDate());
        // Only set when the run is linked. Works with both `Long` and `long` in the DTO (0 / null = no workout).
        if (run.getWorkout() != null) {
            dto.setWorkoutId(run.getWorkout().getId());
        }
        dto.setDistance(run.getDistance());
        dto.setDuration(run.getDuration());
        dto.setAveragePace(run.getAveragePace());
        dto.setAverageHeartRate(run.getAverageHeartRate());
        dto.setElevationGain(run.getElevationGain());
        dto.setRunType(run.getRunType());
        dto.setPerceivedEffort(run.getPerceivedEffort());
        dto.setNotes(run.getNotes());
        return dto;
    }

    private void applyFields(Run run, LocalDate date, double distance, int duration, Type type,
                             int effort, Integer heartRate, Integer elevation, String notes) {
        run.setDate(date);
        run.setDistance(distance);
        run.setDuration(duration);
        run.setAveragePace(duration / distance);
        run.setRunType(type);
        run.setPerceivedEffort(effort);
        run.setAverageHeartRate(heartRate);
        run.setElevationGain(elevation);
        run.setNotes(notes);
    }


    private void linkWorkout(Run run, Long workoutId, RunnerProfile profile) {
        Workout current = run.getWorkout();

        if (workoutId == null) {
            releaseWorkout(current);
            run.setWorkout(null);
            return;
        }

        if (current != null && current.getId() == workoutId) {
            return;
        }

        Workout workout = workoutRepository.findById(workoutId)
                .orElseThrow(() -> new IllegalArgumentException("No such workout!"));

        if (workout.getTrainingWeek() == null
                || workout.getTrainingWeek().getTrainingPlan().getGoal().getRunnerProfile().getId() != profile.getId()) {
            throw new IllegalArgumentException("Workout id is not valid!");
        }

        if (workout.getStatus() != Status.ACTIVE) {
            throw new IllegalArgumentException("This workout is already completed or no longer active.");
        }

        boolean alreadyHasRun = runRepository.findAllByRunnerProfile(profile).stream()
                .anyMatch(other -> other.getWorkout() != null
                        && other.getWorkout().getId() == workout.getId()
                        && other.getId() != run.getId());

        if (alreadyHasRun) {
            throw new IllegalArgumentException(
                    "This workout already has a run. Log this one as an extra run instead.");
        }

        if (Math.abs(ChronoUnit.DAYS.between(workout.getDate(), run.getDate())) > LINK_WINDOW_DAYS) {
            throw new IllegalArgumentException(
                    "The run must be within " + LINK_WINDOW_DAYS + " days of the planned workout.");
        }

        releaseWorkout(current);
        workout.setStatus(Status.COMPLETED);
        workoutRepository.save(workout);
        run.setWorkout(workout);
    }

    private void releaseWorkout(Workout workout) {
        if (workout != null && workout.getStatus() == Status.COMPLETED) {
            workout.setStatus(Status.ACTIVE);
            workoutRepository.save(workout);
        }
    }


    private void replanSafely(RunnerProfile profile) {
        try {
            if (!goalRepository.existsByRunnerProfileAndStatus(profile, Status.ACTIVE)) {
                return;
            }

            healLinkedWorkouts(profile);
            trainingPlanService.generateNewWeeks();
        } catch (RuntimeException e) {
            log.warn("The run was saved, but the plan could not be updated: {}", e.getMessage(), e);
        }
    }


    private void healLinkedWorkouts(RunnerProfile profile) {
        tx.executeWithoutResult(status -> runRepository.findAllByRunnerProfile(profile).forEach(run -> {
            Workout workout = run.getWorkout();

            if (workout != null && workout.getStatus() == Status.ACTIVE) {
                workout.setStatus(Status.COMPLETED);
                workoutRepository.save(workout);
            }
        }));
    }

    private RunnerProfile getRunnerProfile() {
        RunnerProfile profile = currentUserService.getCurrentUser().getRunnerProfile();

        if (profile == null) {
            throw new IllegalStateException("You need to have runner profile to work with runs.");
        }

        return profile;
    }
}