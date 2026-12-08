package org.example.stride.repository;

import org.example.stride.model.entity.Workout;
import org.example.stride.model.enums.Status;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface WorkoutReminderRepository extends JpaRepository<Workout, Long> {

    @Query("select w from Workout w where w.date = :date and w.status = :status")
    List<Workout> findAllByDateAndStatus(@Param("date") LocalDate date, @Param("status") Status status);
}