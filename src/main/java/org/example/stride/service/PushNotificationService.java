package org.example.stride.service;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import nl.martijndwars.webpush.Notification;
import nl.martijndwars.webpush.PushService;
import org.apache.http.HttpResponse;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.example.stride.model.entity.PushSubscription;
import org.example.stride.model.entity.User;
import org.example.stride.repository.PushSubscriptionRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.security.Security;
import java.time.LocalDate;
import java.util.Map;


@Slf4j
@Service
public class PushNotificationService {

    private final PushSubscriptionRepository repository;
    private final ObjectMapper objectMapper;
    private final String publicKey;
    private final String privateKey;
    private final String subject;

    private PushService pushService;

    public PushNotificationService(
            PushSubscriptionRepository repository,
            ObjectMapper objectMapper,
            @Value("${stride.push.public-key:}") String publicKey,
            @Value("${stride.push.private-key:}") String privateKey,
            @Value("${stride.push.subject:mailto:admin@example.com}") String subject
    ) {
        this.repository = repository;
        this.objectMapper = objectMapper;
        this.publicKey = publicKey;
        this.privateKey = privateKey;
        this.subject = subject;
    }

    @PostConstruct
    void init() {
        if (publicKey.isBlank() || privateKey.isBlank()) {
            log.warn("Push notifications are disabled: set stride.push.public-key and stride.push.private-key.");
            return;
        }

        try {
            Security.addProvider(new BouncyCastleProvider());
            pushService = new PushService(publicKey, privateKey, subject);
        } catch (Exception e) {
            log.warn("Push notifications are disabled: {}", e.getMessage());
        }
    }

    public boolean isEnabled() {
        return pushService != null;
    }

    public String getPublicKey() {
        return publicKey;
    }

    @Transactional
    public void subscribe(User user, String endpoint, String p256dh, String auth) {
        PushSubscription subscription = repository.findByEndpoint(endpoint).orElseGet(PushSubscription::new);
        subscription.setUser(user);
        subscription.setEndpoint(endpoint);
        subscription.setP256dh(p256dh);
        subscription.setAuth(auth);

        if (subscription.getCreatedAt() == null) {
            subscription.setCreatedAt(LocalDate.now());
        }

        repository.save(subscription);
    }

    @Transactional
    public void unsubscribe(String endpoint) {
        repository.deleteByEndpoint(endpoint);
    }

    public boolean hasSubscription(User user) {
        return !repository.findAllByUser(user).isEmpty();
    }

    /** Sends the message to every device of the user. Returns how many devices accepted it. */
    @Transactional
    public int sendToUser(User user, String title, String body, String url) {
        if (!isEnabled()) {
            return 0;
        }

        String payload = objectMapper.writeValueAsString(Map.of("title", title, "body", body, "url", url));
        int delivered = 0;

        for (PushSubscription subscription : repository.findAllByUser(user)) {
            try {
                Notification notification = new Notification(
                        subscription.getEndpoint(), subscription.getP256dh(), subscription.getAuth(), payload);
                HttpResponse response = pushService.send(notification);
                int status = response.getStatusLine().getStatusCode();

                if (status == 404 || status == 410) {
                    repository.delete(subscription); // the browser removed this subscription
                } else if (status >= 200 && status < 300) {
                    delivered++;
                } else {
                    log.warn("Push service answered {} for subscription {}", status, subscription.getId());
                }
            } catch (Exception e) {
                log.warn("Could not send push to subscription {}: {}", subscription.getId(), e.getMessage());
            }
        }

        return delivered;
    }
}