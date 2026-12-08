package org.example.stride.repository;

import org.example.stride.model.entity.PushSubscription;
import org.example.stride.model.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PushSubscriptionRepository extends JpaRepository<PushSubscription, Long> {
    Optional<PushSubscription> findByEndpoint(String endpoint);

    List<PushSubscription> findAllByUser(User user);

    void deleteByEndpoint(String endpoint);
}