package com.manishKumar.uptimemonitor.uptime_monitor.Services;

import com.manishKumar.uptimemonitor.uptime_monitor.Entities.Monitor;
import com.manishKumar.uptimemonitor.uptime_monitor.Repositories.MonitorRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.net.SocketTimeoutException;

@Service
@RequiredArgsConstructor
@Slf4j
public class HealthCheckService {
    public static final String HTTP_ERROR = "HTTP_ERROR";
    public static final String TIMEOUT = "TIMEOUT";
    public static final String CONNECTION = "CONNECTION";
    public static final String UNEXPECTED = "UNEXPECTED";

    private final MonitorRepository monitorRepository;
    private final CheckResultService checkResultService;
    private final RestClient restClient;
    private final AlertService alertService;
    private final RecoveryAlertService recoveryAlertService;


    @Async("healthCheckExecutor")
    public void performHealthCheckAsync(Long monitorId) {
        Monitor monitor = monitorRepository.findById(monitorId).orElse(null);
        if (monitor == null) {
            log.warn("Monitor with ID {} not found", monitorId);
            return;
        }

        long startTime = System.currentTimeMillis();
        boolean isUp = false;
        Integer statusCode = null;
        String errorType = null;

        try {
            var response = restClient.get()
                    .uri(monitor.getUrl())
                    .retrieve()
                    .toBodilessEntity();
            statusCode = response.getStatusCode().value();
            isUp = response.getStatusCode().is2xxSuccessful();
            if (!isUp) {
                errorType = HTTP_ERROR;
            }
        } catch (RestClientResponseException ex) {
            statusCode = ex.getStatusCode().value();
            errorType = HTTP_ERROR;
            log.warn("HTTP {} for monitor {} ({})", statusCode, monitorId, monitor.getName());
        } catch (ResourceAccessException ex) {
            errorType = ex.getCause() instanceof SocketTimeoutException ? TIMEOUT : CONNECTION;
            log.warn("{} for monitor {} ({})", errorType, monitorId, monitor.getName());
        } catch (Exception ex) {
            errorType = UNEXPECTED;
            log.error("Unexpected error for monitor {}: {}", monitorId, ex.getClass().getSimpleName());
        }
        long responseTimeMs = System.currentTimeMillis() - startTime;

        var outcome = checkResultService.record(monitorId, statusCode, errorType, isUp, responseTimeMs);
        if (outcome.isEmpty()) {
            return;
        }
        int before = outcome.get().failuresBefore();
        int after = outcome.get().failuresAfter();
        log.info("Check finished | monitor={} ({}) up={} status={} error={} latency={}ms failures={}",
                monitorId, monitor.getName(), isUp, statusCode, errorType, responseTimeMs, after);

        monitor.setConsecutiveFailures(after);

        if (!isUp && after == 3) {
            alertService.sendDowntimeAlert(monitor, describe(statusCode, errorType));
        }
        if (isUp && before >= 3) {
            recoveryAlertService.sendRecoveryAlert(monitor);
        }
    }

    private String describe(Integer statusCode, String errorType) {
        return statusCode != null ? "HTTP " + statusCode : errorType;
    }
}