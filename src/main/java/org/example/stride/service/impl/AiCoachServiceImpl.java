package org.example.stride.service.impl;

import lombok.RequiredArgsConstructor;
import org.example.stride.model.entity.Goal;
import org.example.stride.model.entity.Run;
import org.example.stride.model.entity.RunnerProfile;
import org.example.stride.model.enums.Status;
import org.example.stride.repository.GoalRepository;
import org.example.stride.repository.RunRepository;
import org.example.stride.service.AiCoachService;
import org.example.stride.service.session.CurrentUserService;
import org.example.stride.tools.GoalTools;
import org.example.stride.tools.RunTools;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.sts.endpoints.internal.Value;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AiCoachServiceImpl implements AiCoachService {

    private final ChatClient chatClient;
    private final CurrentUserService currentUserService;
    private final GoalRepository goalRepository;
    private final RunRepository runRepository;
    private final RunTools runTools;
    private final GoalTools goalTools;

    @Override
    public String askCoach(String userMassage) {
        RunnerProfile runnerProfile = currentUserService.getCurrentUser().getRunnerProfile();
        String runnerContext = buildRunnerContext(runnerProfile);

        return chatClient.prompt()
                .tools(runTools, goalTools)
                .user(runnerContext + "\n\nRunner's question:\n" + userMassage)
                .call()
                .content();
    }

    private String buildRunnerContext(RunnerProfile profile) {
        if (profile == null) {
            return "Runner context: The user has not set up a runner profile yet.";
        }

        StringBuilder sb = new StringBuilder();
        sb.append("Runner context:\n");
        sb.append(String.format("- Experience level: %s%n", profile.getExperienceLevel()));
        sb.append(String.format("- Runs per week: %d%n", profile.getRunsPerWeek()));
        sb.append(String.format("- Average weekly distance: %.1f km%n", profile.getAverageWeeklyDistance()));
        sb.append(String.format("- Longest recent run: %.1f km%n", profile.getLongestRecentRun()));
        sb.append(String.format("- Average pace: %s /km%n", formatPace(profile.getAveragePaceSeconds())));

        goalRepository.findFirstByRunnerProfileAndStatusOrderByCreatedAtDesc(profile, Status.ACTIVE)
                .ifPresent(goal -> appendGoalContext(sb, goal));

        List<Run> recentRuns = runRepository.findAllByRunnerProfileAndDateAfter(
                profile,
                LocalDate.now().minusDays(14)
        );

        if (!recentRuns.isEmpty()) {
            double avgEffort = recentRuns.stream()
                    .mapToInt(Run::getPerceivedEffort)
                    .average()
                    .orElse(0);
            sb.append(String.format("- Recent runs (last 14 days): %d runs, average RPE: %.1f/10%n",
                    recentRuns.size(), avgEffort));
        } else {
            sb.append("- Recent runs (last 14 days): None logged yet.\n");
        }

        return sb.toString();
    }

    private void appendGoalContext(StringBuilder sb, Goal goal) {
        sb.append(String.format("- Active goal: %.1f km in %s%s%n",
                goal.getTargetDistance(),
                formatTime(goal.getTargetTimeSeconds()),
                goal.getTargetDate() != null ? " (target date: " + goal.getTargetDate() + ")" : ""));
    }

    private String formatPace(double secondsPerKm) {
        int total = (int) Math.round(secondsPerKm);
        return String.format("%d:%02d", total / 60, total % 60);
    }

    private String formatTime(int totalSeconds) {
        return String.format("%d:%02d:%02d", totalSeconds / 3600, (totalSeconds % 3600) / 60, totalSeconds % 60);
    }
}
