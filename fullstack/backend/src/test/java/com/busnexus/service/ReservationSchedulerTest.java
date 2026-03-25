package com.busnexus.service;

import com.busnexus.entity.NotificationPreferenceEntity;
import com.busnexus.entity.ReservationEntity;
import com.busnexus.entity.RouteEntity;
import com.busnexus.entity.StopEntity;
import com.busnexus.entity.UserEntity;
import com.busnexus.repository.NotificationPreferenceRepository;
import com.busnexus.repository.ReservationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReservationSchedulerTest {

    @Mock private ReservationRepository reservationRepository;
    @Mock private NotificationPreferenceRepository notificationPreferenceRepository;
    @Mock private NotificationService notificationService;

    private ReservationScheduler scheduler;

    @BeforeEach
    void setUp() {
        scheduler = new ReservationScheduler(reservationRepository, notificationPreferenceRepository, notificationService);
    }

    @Test
    void shouldQueueReminderForUpcomingReservation() {
        ReservationEntity reservation = reservation(false, OffsetDateTime.now().plusMinutes(5));
        NotificationPreferenceEntity preference = new NotificationPreferenceEntity();
        preference.setEnabled(true);
        preference.setDndEnabled(false);
        preference.setDndStart(LocalTime.parse("22:00"));
        preference.setDndEnd(LocalTime.parse("07:00"));
        preference.setRemindBeforeMinutes(10);

        when(reservationRepository.findByStatusAndReminderQueuedAtIsNullAndScheduledStartTimeBefore(eq("RESERVED"), any()))
                .thenReturn(List.of(reservation));
        when(reservationRepository.findByStatusAndScheduledStartTimeBefore(eq("RESERVED"), any())).thenReturn(List.of());
        when(notificationPreferenceRepository.findByUser_Id(1L)).thenReturn(Optional.of(preference));

        scheduler.queueReservationNotifications();

        verify(notificationService).queueTemplateNotification(eq(1L), eq("REMINDER_UPCOMING"), eq("REMINDER_UPCOMING"), any(), any(), eq("system-scheduler"));
        verify(reservationRepository, atLeastOnce()).save(reservation);
    }

    @Test
    void shouldMarkReservationMissedFiveMinutesAfterStart() {
        ReservationEntity reservation = reservation(false, OffsetDateTime.now().minusMinutes(6));
        when(reservationRepository.findByStatusAndReminderQueuedAtIsNullAndScheduledStartTimeBefore(eq("RESERVED"), any())).thenReturn(List.of());
        when(reservationRepository.findByStatusAndScheduledStartTimeBefore(eq("RESERVED"), any())).thenReturn(List.of(reservation));

        scheduler.queueReservationNotifications();

        verify(notificationService).queueTemplateNotification(eq(1L), eq("MISSED_CHECKIN"), eq("MISSED_CHECKIN"), any(), any(), eq("system-scheduler"));
        verify(reservationRepository, atLeastOnce()).save(reservation);
    }

    private ReservationEntity reservation(boolean missed, OffsetDateTime scheduledStart) {
        UserEntity user = mock(UserEntity.class);
        when(user.getId()).thenReturn(1L);
        StopEntity stop = mock(StopEntity.class);
        when(stop.getStopName()).thenReturn("Central Park Stop");
        RouteEntity route = mock(RouteEntity.class);
        when(route.getRouteNumber()).thenReturn("12");

        ReservationEntity reservation = new ReservationEntity();
        reservation.setUser(user);
        reservation.setStop(stop);
        reservation.setRoute(route);
        reservation.setStatus("RESERVED");
        reservation.setMissedCheckinNotified(missed);
        reservation.setScheduledStartTime(scheduledStart);
        reservation.setCreatedAt(OffsetDateTime.now());
        reservation.setUpdatedAt(OffsetDateTime.now());
        return reservation;
    }
}
