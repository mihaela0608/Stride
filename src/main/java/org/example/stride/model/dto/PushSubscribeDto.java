package org.example.stride.model.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class PushSubscribeDto {

    @NotBlank(message = "Subscription endpoint is required.")
    private String endpoint;

    private String p256dh;

    private String auth;
}