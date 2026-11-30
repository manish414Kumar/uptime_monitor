package com.manishKumar.uptimemonitor.uptime_monitor.Services;

import com.manishKumar.uptimemonitor.uptime_monitor.Entities.Check;
import com.manishKumar.uptimemonitor.uptime_monitor.Repositories.CheckRepository;
import com.manishKumar.uptimemonitor.uptime_monitor.Repositories.MonitorRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class CheckResultService {

    public record Outcome(int failuresBefore, int failuresAfter) {}

    private final CheckRepository checkRepository;
    private final MonitorRepository monitorRepository;

    @Transactional
    public Optional<Outcome> record(Long monitorId, Integer statusCode, String errorType,
                                    boolean isUp, long responseTimeMs) {
        Optional<Integer> before = monitorRepository.findConsecutiveFailures(monitorId);
        if (before.isEmpty()) {
            log.warn("Monitor {} no longer exists, discarding check result", monitorId);
            return Optional.empty();
        }

        try {
            Check check = Check.builder()
                    .monitor(monitorRepository.getReferenceById(monitorId))
                    .statusCode(statusCode)
                    .errorType(errorType)
                    .isUp(isUp)
                    .responseTimeMs(responseTimeMs)
                    .build();
            checkRepository.saveAndFlush(check);
        } catch (DataIntegrityViolationException ex) {
            log.warn("Monitor {} was deleted while its check ran, discarding result", monitorId);
            return Optional.empty();
        }

        if (isUp) {
            monitorRepository.resetFailures(monitorId);
        } else {
            monitorRepository.incrementFailures(monitorId);
        }
        int after = monitorRepository.findConsecutiveFailures(monitorId).orElse(0);
        return Optional.of(new Outcome(before.get(), after));
    }
}