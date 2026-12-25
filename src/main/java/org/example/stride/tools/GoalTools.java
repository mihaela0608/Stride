package org.example.stride.tools;

import lombok.RequiredArgsConstructor;
import org.example.stride.model.dto.GoalCreationDto;
import org.example.stride.model.dto.GoalResponseDto;
import org.example.stride.service.GoalService;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;

@Component
@RequiredArgsConstructor
public class GoalTools {

    private final GoalService goalService;

    public record GoalRequest(
            @ToolParam(description = "Target distance in kilometers (e.g. 5, 10, 21.1, 42.2)") double targetDistanceKm,
            @ToolParam(description = "Target hours (0 or more)", required = false) Integer targetHours,
            @ToolParam(description = "Target minutes (0-59)", required = false) Integer targetMinutes,
            @ToolParam(description = "Target seconds (0-59)", required = false) Integer targetSeconds,
            @ToolParam(description = "Optional target race date in YYYY-MM-DD format", required = false) String targetDate
    ) {}

    @Tool(description = "Get all goals for the current runner, including their status.")
    public String getAllGoals() {
        try {
            List<GoalResponseDto> goals = goalService.getAll();
            if (goals.isEmpty()) {
                return "The runner has no goals yet.";
            }

            StringBuilder sb = new StringBuilder("Runner's goals:\n");
            for (GoalResponseDto g : goals) {
                sb.append(String.format("- %.1f km | Target time: %ds | Target date: %s | Status: %s%n",
                        g.getTargetDistance(),
                        g.getTargetTimeSeconds(),
                        g.getTargetDate() != null ? g.getTargetDate() : "none",
                        g.getStatus()));
            }
            return sb.toString();
        } catch (RuntimeException e) {
            return "Error: " + e.getMessage();
        }
    }

    @Tool(description = "Create a brand new active running goal with automatic assessment and training plan generation. Fails if the runner already has an active goal (use replaceGoal instead).")
    public String createGoal(GoalRequest req) {
        try {
            GoalCreationDto dto = buildGoalDto(req);
            goalService.createGoal(dto);
            return String.format("Active goal created successfully: %.1f km.", req.targetDistanceKm());
        } catch (RuntimeException e) {
            return "Error creating goal: " + e.getMessage();
        }
    }

    @Tool(description = "Replace the runner's currently active goal with a new one. Marks the old goal as REPLACED and generates a new assessment and training plan.")
    public String replaceGoal(GoalRequest req) {
        try {
            GoalCreationDto dto = buildGoalDto(req);
            goalService.replaceGoal(dto);
            return String.format("Active goal replaced successfully with new goal: %.1f km.", req.targetDistanceKm());
        } catch (RuntimeException e) {
            return "Error replacing goal: " + e.getMessage();
        }
    }

    @Tool(description = "Mark the runner's currently active goal as COMPLETED.")
    public String completeActiveGoal() {
        try {
            boolean completed = goalService.completeActiveGoal();
            return completed
                    ? "Active goal has been marked as COMPLETED."
                    : "No active goal was found to complete.";
        } catch (RuntimeException e) {
            return "Error completing goal: " + e.getMessage();
        }
    }

    private GoalCreationDto buildGoalDto(GoalRequest req) {
        GoalCreationDto dto = new GoalCreationDto();
        dto.setTargetDistance(req.targetDistanceKm());
        dto.setTargetHours(req.targetHours() != null ? req.targetHours() : 0);
        dto.setTargetMinutes(req.targetMinutes() != null ? req.targetMinutes() : 0);
        dto.setTargetSeconds(req.targetSeconds() != null ? req.targetSeconds() : 0);
        if (req.targetDate() != null && !req.targetDate().isBlank()) {
            dto.setTargetDate(LocalDate.parse(req.targetDate()));
        }
        return dto;
    }
}