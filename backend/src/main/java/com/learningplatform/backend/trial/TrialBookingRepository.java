package com.learningplatform.backend.trial;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TrialBookingRepository extends JpaRepository<TrialBooking, UUID> {

    @Query("select b from TrialBooking b join fetch b.course order by b.createdAt desc")
    List<TrialBooking> findAllWithCourse();

    @Query("select b from TrialBooking b join fetch b.course where b.status = :status order by b.createdAt desc")
    List<TrialBooking> findByStatusWithCourse(@Param("status") String status);

    @Query("select b from TrialBooking b join fetch b.course where b.id = :id")
    Optional<TrialBooking> findByIdWithCourse(@Param("id") UUID id);
}
