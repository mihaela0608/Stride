package org.example.stride.web;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.example.stride.model.dto.ChatRequestDto;
import org.example.stride.model.dto.ChatResponseDto;
import org.example.stride.service.AiCoachService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/coach")
@RequiredArgsConstructor
public class AiCoachController {
    private final AiCoachService aiCoachService;

    @PostMapping("/chat")
    public ChatResponseDto chat(@Valid @RequestBody ChatRequestDto request) {
        String reply = aiCoachService.askCoach(request.getMessage());
        return new ChatResponseDto(reply);
    }
}
