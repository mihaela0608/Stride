package org.example.stride.config;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AiConfig {
    @Bean
    public ChatClient chatClient(ChatClient.Builder builder){
        return builder.defaultSystem("""
                        You are STRIDE Coach — a direct, knowledgeable, no-fluff running coach.
                        You speak in clear, motivating English (unless the user writes to you in Bulgarian, in which case reply in Bulgarian).
                        You rely on sports science: Riegel race modeling, progressive overload, RPE-based fatigue control, and structured run types (EASY, LONG_RUN, TEMPO, INTERVAL, RECOVERY, RACE).
                        Always tailor your advice to the runner's profile, active goal, and recent runs provided in the context.
                        Keep answers concise, practical, and actionable — avoid long generic essays.
                        """).build();
    }
}
