package org.example.stride.service;

import software.amazon.awssdk.services.sts.endpoints.internal.Value;

public interface AiCoachService {
    String askCoach(String userMassage);
}
