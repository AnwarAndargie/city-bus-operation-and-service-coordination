package com.busnexus.service;

import com.busnexus.entity.NotificationPreferenceEntity;
import com.busnexus.entity.ReservationEntity;
import com.busnexus.repository.NotificationPreferenceRepository;
import com.busnexus.repository.ReservationRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.Map;

@Component
public class ReservationScheduler {

    private final ReservationRepository reservationRepository;
    private final NotificationPreferenceRepository notificationPreferenceRepository;
    private final NotificationService notificationService;

    public ReservationScheduler(ReservationRepository reservationRepository,
                                NotificationPreferenceRepository notificationPreferenceRepository,
                                NotificationService notificationService) {
        this.reservationRepository = reservationRepository;
        this.notificationPreferenceRepository = notificationPreferenceRepository;
        this.notificationService = notificationService;
    }

    @Scheduled(fixedDelay = 60000)
    @Transactional
    public void queueReservationNotifications() {
        OffsetDateTime now = OffsetDateTime.now();
        reservationRepository.findByStatusAndReminderQueuedAtIsNullAndScheduledStartTimeBefore("RESERVED", now.plusMinutes(120))
                .forEach(this::queueUpcomingReminderIfDue);

        reservationRepository.findByStatusAndScheduledStartTimeBefore("RESERVED", now.minusMinutes(5))
                .stream()
                .filter(reservation -> !reservation.isMissedCheckinNotified())
                .forEach(this::queueMissedCheckin);
    }

    private void queueUpcomingReminderIfDue(ReservationEntity reservation) {
        NotificationPreferenceEntity preference = notificationPreferenceRepository.findByUser_Id(reservation.getUser().getId()).orElse(null);
        int remindBeforeMinutes = preference == null ? 10 : preference.getRemindBeforeMinutes();
        OffsetDateTime now = OffsetDateTime.now();
        OffsetDateTime reminderTime = reservation.getScheduledStartTime().minusMinutes(remindBeforeMinutes);
        if (!reminderTime.isAfter(now)) {
            notificationService.queueTemplateNotification(
                    reservation.getUser().getId(),
                    "REMINDER_UPCOMING",
                    "REMINDER_UPCOMING",
                    Map.of("minutes", remindBeforeMinutes, "routeNumber", reservation.getRoute().getRouteNumber(), "stopName", reservation.getStop().getStopName()),
                    now,
                    "system-scheduler"
            );
            reservation.setReminderQueuedAt(now);
            reservation.setUpdatedAt(now);
            reservationRepository.save(reservation);
        }
    }

    private void queueMissedCheckin(ReservationEntity reservation) {
        OffsetDateTime now = OffsetDateTime.now();
        reservation.setStatus("MISSED");
        reservation.setMissedCheckinNotified(true);
        reservation.setUpdatedAt(now);
        reservationRepository.save(reservation);
        notificationService.queueTemplateNotification(
                reservation.getUser().getId(),
                "MISSED_CHECKIN",
                "MISSED_CHECKIN",
                Map.of("routeNumber", reservation.getRoute().getRouteNumber(), "stopName", reservation.getStop().getStopName()),
                now,
                "system-scheduler"
        );
    }
}
