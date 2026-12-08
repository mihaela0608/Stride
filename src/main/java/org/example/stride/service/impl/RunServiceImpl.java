package org.example.stride.service.impl;

import lombok.RequiredArgsConstructor;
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
import org.modelmapper.ModelMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
@RequiredArgsConstructor
public class RunServiceImpl implements RunService {

    private static final int LINK_WINDOW_DAYS = 3;

    private final RunRepository runRepository;
    private final ModelMapper modelMapper;
    private final CurrentUserService currentUserService;
    private final WorkoutRepository workoutRepository;
    private final GoalRepository goalRepository;
    private final TrainingPlanService trainingPlanService;

    @Override
    @Transactional
    public void addRun(RunCreationDto dto) {
        RunnerProfile profile = getRunnerProfile();

        Run run = new Run();
        applyFields(run, dto.getDate(), dto.getDistance(), dto.getDuration(), dto.getRunType(),
                dto.getPerceivedEffort(), dto.getAverageHeartRate(), dto.getElevationGain(), dto.getNotes());
        run.setRunnerProfile(profile);
        linkWorkout(run, dto.getWorkoutId(), profile);

        runRepository.save(run);
        replanIfPossible(profile);
    }

    @Override
    @Transactional(readOnly = true)
    public List<RunResponseDto> getAll() {
        return runRepository.findAllByRunnerProfile(getRunnerProfile()).stream().map(run -> {
            RunResponseDto dto = new RunResponseDto();
            modelMapper.map(run, dto);
            dto.setWorkoutId(run.getWorkout() == null ? null : run.getWorkout().getId());
            return dto;
        }).toList();
    }

    @Override
    @Transactional
    public void updateRun(Long id, RunUpdateDto dto) {
        RunnerProfile profile = getRunnerProfile();
        Run run = runRepository.findByIdAndRunnerProfile(id, profile)
                .orElseThrow(() -> new IllegalArgumentException("You can't change other users' runs."));


        applyFields(run, dto.getDate(), dto.getDistance(), dto.getDuration(), dto.getRunType(),
                dto.getPerceivedEffort(), dto.getAverageHeartRate(), dto.getElevationGain(), dto.getNotes());
        linkWorkout(run, dto.getWorkoutId(), profile);

        runRepository.save(run);
        replanIfPossible(profile);
    }

    @Override
    @Transactional
    public void deleteRun(Long id) {
        RunnerProfile profile = getRunnerProfile();
        Run run = runRepository.findByIdAndRunnerProfile(id, profile)
                .orElseThrow(() -> new IllegalArgumentException("You can't delete other users' runs."));

        releaseWorkout(run.getWorkout());
        runRepository.delete(run);
        replanIfPossible(profile);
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

    private void replanIfPossible(RunnerProfile profile) {
        if (goalRepository.existsByRunnerProfileAndStatus(profile, Status.ACTIVE)) {
            trainingPlanService.generateNewWeeks();
        }
    }

    private RunnerProfile getRunnerProfile() {
        RunnerProfile profile = currentUserService.getCurrentUser().getRunnerProfile();

        if (profile == null) {
            throw new IllegalStateException("You need to have runner profile to work with runs.");
        }

        return profile;
    }
}