package com.manishKumar.uptimemonitor.uptime_monitor.Repositories;

import com.manishKumar.uptimemonitor.uptime_monitor.Entities.Monitor;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MonitorRepository extends JpaRepository<Monitor, Long> {
    List<Monitor> findByIsActiveTrue();
    List<Monitor> findByUserId(Long userId);
    List<Monitor> findByIsActiveTrueAndIsPublicTrue();
    boolean existsByUserIdAndNameIgnoreCase(Long userId, String name);
    boolean existsByUserIdAndUrl(Long userId, String url);

    @Modifying
    @Query("UPDATE Monitor m SET m.consecutiveFailures = m.consecutiveFailures + 1 WHERE m.id = :id")
    int incrementFailures(@Param("id") Long id);

    @Modifying
    @Query("UPDATE Monitor m SET m.consecutiveFailures = 0 WHERE m.id = :id")
    int resetFailures(@Param("id") Long id);

    @Query("SELECT m.consecutiveFailures FROM Monitor m WHERE m.id = :id")
    Optional<Integer> findConsecutiveFailures(@Param("id") Long id);

}
