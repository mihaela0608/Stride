package org.example.stride.tools;

import lombok.RequiredArgsConstructor;
import org.example.stride.model.dto.RunCreationDto;
import org.example.stride.model.dto.RunResponseDto;
import org.example.stride.model.dto.RunUpdateDto;
import org.example.stride.model.enums.Type;
import org.example.stride.service.RunService;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;

@Component
@RequiredArgsConstructor
public class RunTools {

    private final RunService runService;

    public record AddRunRequest(
            @ToolParam(description = "Date in YYYY-MM-DD format. Omit or leave empty for today.", required = false) String date,
            @ToolParam(description = "Distance in kilometers (e.g. 6.5)") double distanceKm,
            @ToolParam(description = "Total duration in seconds (e.g. 2100 for 35 minutes)") int durationSeconds,
            @ToolParam(description = "Type of run: EASY, LONG_RUN, TEMPO, INTERVAL, RECOVERY, RACE") String runType,
            @ToolParam(description = "Perceived effort (RPE) from 1 to 10") int perceivedEffort,
            @ToolParam(description = "Optional planned workout ID to link this run to", required = false) Long workoutId,
            @ToolParam(description = "Optional average heart rate (bpm)", required = false) Integer averageHeartRate,
            @ToolParam(description = "Optional elevation gain in meters", required = false) Integer elevationGain,
            @ToolParam(description = "Optional notes about the run", required = false) String notes
    ) {}

    public record UpdateRunRequest(
            @ToolParam(description = "ID of the run to update") Long runId,
            @ToolParam(description = "Date in YYYY-MM-DD format") String date,
            @ToolParam(description = "Distance in kilometers") double distanceKm,
            @ToolParam(description = "Total duration in seconds") int durationSeconds,
            @ToolParam(description = "Type of run: EASY, LONG_RUN, TEMPO, INTERVAL, RECOVERY, RACE") String runType,
            @ToolParam(description = "Perceived effort (RPE) from 1 to 10") int perceivedEffort,
            @ToolParam(description = "Optional workout ID to link. Omit to unlink.", required = false) Long workoutId,
            @ToolParam(description = "Optional average heart rate (bpm)", required = false) Integer averageHeartRate,
            @ToolParam(description = "Optional elevation gain in meters", required = false) Integer elevationGain,
            @ToolParam(description = "Optional notes about the run", required = false) String notes
    ) {}

    public record DeleteRunRequest(
            @ToolParam(description = "ID of the run to delete") Long runId
    ) {}

    @Tool(description = "Get all logged runs for the current runner.")
    public String getAllRuns() {
        try {
            List<RunResponseDto> runs = runService.getAll();
            if (runs.isEmpty()) {
                return "The runner has no logged runs yet.";
            }

            StringBuilder sb = new StringBuilder("Logged runs:\n");
            for (RunResponseDto r : runs) {
                sb.append(String.format(
                        "- ID: %d | Date: %s | %.1f km | Duration: %ds | Pace: %.1f s/km | Type: %s | RPE: %d/10 | WorkoutID: %s | Notes: %s%n",
                        r.getId(),
                        r.getDate(),
                        r.getDistance(),
                        r.getDuration(),
                        r.getAveragePace(),
                        r.getRunType(),
                        r.getPerceivedEffort(),
                        r.getWorkoutId() != null ? r.getWorkoutId() : "none",
                        r.getNotes() != null ? r.getNotes() : "none"
                ));
            }
            return sb.toString();
        } catch (RuntimeException e) {
            return "Error: " + e.getMessage();
        }
    }

    @Tool(description = "Log a new completed run for the current runner. Automatically recalculates pace and updates the training plan.")
    public String addRun(AddRunRequest req) {
        try {
            RunCreationDto dto = new RunCreationDto();
            dto.setDate(req.date() != null && !req.date().isBlank() ? LocalDate.parse(req.date()) : LocalDate.now());
            dto.setDistance(req.distanceKm());
            dto.setDuration(req.durationSeconds());
            dto.setRunType(parseRunType(req.runType()));
            dto.setPerceivedEffort(req.perceivedEffort());
            dto.setWorkoutId(req.workoutId());
            dto.setAverageHeartRate(req.averageHeartRate());
            dto.setElevationGain(req.elevationGain());
            dto.setNotes(req.notes());

            runService.addRun(dto);
            return String.format("Successfully logged run: %.1f km (%s) in %d seconds, RPE %d/10 on %s.",
                    dto.getDistance(), dto.getRunType(), dto.getDuration(), dto.getPerceivedEffort(), dto.getDate());
        } catch (RuntimeException e) {
            return "Error logging run: " + e.getMessage();
        }
    }

    @Tool(description = "Update an existing logged run by its ID. Always check the run ID using getAllRuns first.")
    public String updateRun(UpdateRunRequest req) {
        try {
            RunUpdateDto dto = new RunUpdateDto();
            dto.setDate(LocalDate.parse(req.date()));
            dto.setDistance(req.distanceKm());
            dto.setDuration(req.durationSeconds());
            dto.setRunType(parseRunType(req.runType()));
            dto.setPerceivedEffort(req.perceivedEffort());
            dto.setWorkoutId(req.workoutId());
            dto.setAverageHeartRate(req.averageHeartRate());
            dto.setElevationGain(req.elevationGain());
            dto.setNotes(req.notes());

            runService.updateRun(req.runId(), dto);
            return String.format("Successfully updated run ID %d.", req.runId());
        } catch (RuntimeException e) {
            return "Error updating run: " + e.getMessage();
        }
    }

    @Tool(description = "Delete a logged run by its ID. Always confirm the run ID using getAllRuns first.")
    public String deleteRun(DeleteRunRequest req) {
        try {
            runService.deleteRun(req.runId());
            return "Successfully deleted run ID " + req.runId() + ".";
        } catch (RuntimeException e) {
            return "Error deleting run: " + e.getMessage();
        }
    }

    private Type parseRunType(String raw) {
        if (raw == null || raw.isBlank()) {
            return Type.EASY;
        }
        try {
            return Type.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return Type.EASY;
        }
    }
}