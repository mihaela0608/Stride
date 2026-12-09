package org.example.stride.web;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.example.stride.model.dto.PushSubscribeDto;
import org.example.stride.model.entity.User;
import org.example.stride.service.PushNotificationService;
import org.example.stride.service.session.CurrentUserService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/push")
@RequiredArgsConstructor
public class PushController {

    private final PushNotificationService pushService;
    private final CurrentUserService currentUserService;

    @GetMapping("/public-key")
    public ResponseEntity<Map<String, String>> publicKey() {
        if (!pushService.isEnabled()) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of("message", "Push notifications are not configured on the server."));
        }

        return ResponseEntity.ok(Map.of("publicKey", pushService.getPublicKey()));
    }

    @PostMapping("/subscribe")
    public ResponseEntity<Map<String, String>> subscribe(@Valid @RequestBody PushSubscribeDto dto) {
        if (dto.getP256dh() == null || dto.getP256dh().isBlank() || dto.getAuth() == null || dto.getAuth().isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Subscription keys are missing."));
        }

        pushService.subscribe(currentUserService.getCurrentUser(), dto.getEndpoint(), dto.getP256dh(), dto.getAuth());
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("message", "Reminders are on."));
    }

    @PostMapping("/unsubscribe")
    public ResponseEntity<Map<String, String>> unsubscribe(@Valid @RequestBody PushSubscribeDto dto) {
        pushService.unsubscribe(dto.getEndpoint());
        return ResponseEntity.ok(Map.of("message", "Reminders are off."));
    }

    @PostMapping("/test")
    public ResponseEntity<Map<String, String>> test() {
        User user = currentUserService.getCurrentUser();
        int sent = pushService.sendToUser(user, "STRIDE reminders are on",
                "You will get a message on days when a workout is planned.", "/pages/dashboard.html");

        if (sent == 0) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("message", "Could not deliver a test notification to your devices."));
        }

        return ResponseEntity.ok(Map.of("message", "Test notification sent."));
    }
}