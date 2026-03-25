package com.busnexus.service;

import com.busnexus.auth.AuthzService;
import com.busnexus.auth.CurrentUser;
import com.busnexus.common.AppException;
import com.busnexus.dto.passenger.CreateReservationRequest;
import com.busnexus.dto.passenger.NotificationPreferenceRequest;
import com.busnexus.entity.*;
import com.busnexus.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PassengerServiceTest {

    @Mock private AuthzService authzService;
    @Mock private StopRepository stopRepository;
    @Mock private RouteRepository routeRepository;
    @Mock private RouteStopRepository routeStopRepository;
    @Mock private SortingRuleWeightRepository sortingRuleWeightRepository;
    @Mock private NotificationPreferenceRepository notificationPreferenceRepository;
    @Mock private UserRepository userRepository;
    @Mock private MessageRepository messageRepository;
    @Mock private ReservationRepository reservationRepository;
    @Mock private NotificationService notificationService;

    private PassengerService passengerService;

    @BeforeEach
    void setUp() {
        passengerService = new PassengerService(
                authzService,
                stopRepository,
                routeRepository,
                routeStopRepository,
                sortingRuleWeightRepository,
                notificationPreferenceRepository,
                userRepository,
                messageRepository,
                reservationRepository,
                notificationService,
                new SearchScoringService(),
                new SearchTextMatcherService()
        );
        when(authzService.requireRole("PASSENGER")).thenReturn(new CurrentUser(1L, "passenger01", Set.of("PASSENGER"), "t"));
    }

    @Test
    void suggestionsShouldRespectLimitBoundary() {
        StopEntity stop = stop(10L, "Central Park Stop", "zhong xin yuan zhan", new BigDecimal("0.87"));
        when(stopRepository.findAll()).thenReturn(List.of(stop));
        assertEquals(1, passengerService.suggestions("central", 10).size());
    }

    @Test
    void searchShouldCalculateFinalScoreUsingWeights() {
        SortingRuleWeightEntity weights = new SortingRuleWeightEntity();
        weights.setFrequencyPriorityWeight(new BigDecimal("0.6"));
        weights.setStopPopularityWeight(new BigDecimal("0.4"));
        StopEntity stop = stop(10L, "Central Park Stop", "zhong xin yuan zhan", new BigDecimal("0.87"));
        when(sortingRuleWeightRepository.findByActiveTrueOrderByIdDesc()).thenReturn(List.of(weights));
        when(stopRepository.findAll()).thenReturn(List.of(stop));
        when(routeRepository.findByRouteNumberContainingIgnoreCase("central")).thenReturn(List.of());
        when(routeStopRepository.findByStop_Id(10L)).thenReturn(List.of(routeStop("12"), routeStop("23")));

        var page = passengerService.search("central", 1, 20);

        assertEquals(1, page.items().size());
        assertEquals(new BigDecimal("0.468"), page.items().get(0).finalScore());
    }

    @Test
    void updatePreferenceShouldRejectInvalidTimeFormat() {
        NotificationPreferenceEntity preference = preference();
        when(notificationPreferenceRepository.findByUser_Id(1L)).thenReturn(Optional.of(preference));

        AppException ex = assertThrows(AppException.class, () -> passengerService.updatePreference(
                new NotificationPreferenceRequest(true, true, "25:00", "07:00", 10)));

        assertEquals("VALIDATION_ERROR", ex.getErrorCode());
    }

    @Test
    void createReservationShouldPersistWhenRouteServesStop() {
        StopEntity stop = stop(21L, "Central Park Stop", "zhong xin yuan zhan", new BigDecimal("0.87"));
        RouteEntity route = route(31L, "12");
        UserEntity user = user(1L, "passenger01");

        when(stopRepository.findById(21L)).thenReturn(Optional.of(stop));
        when(routeRepository.findByRouteNumberIgnoreCase("12")).thenReturn(Optional.of(route));
        when(routeStopRepository.findByRoute_Id(31L)).thenReturn(List.of(routeStop(route, stop)));
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(reservationRepository.save(any(ReservationEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        var response = passengerService.createReservation(new CreateReservationRequest(21L, "12", OffsetDateTime.now().plusMinutes(30)));

        assertEquals("RESERVED", response.status());
        assertEquals("12", response.routeNumber());
    }

    @Test
    void createReservationShouldFailWhenRouteDoesNotServeStop() {
        StopEntity stop = stop(21L, "Central Park Stop", "zhong xin yuan zhan", new BigDecimal("0.87"));
        RouteEntity route = route(31L, "12");
        StopEntity otherStop = stop(22L, "River East Stop", "he dong zhan", new BigDecimal("0.62"));

        when(stopRepository.findById(21L)).thenReturn(Optional.of(stop));
        when(routeRepository.findByRouteNumberIgnoreCase("12")).thenReturn(Optional.of(route));
        when(routeStopRepository.findByRoute_Id(31L)).thenReturn(List.of(routeStop(route, otherStop)));

        assertThrows(AppException.class, () -> passengerService.createReservation(
                new CreateReservationRequest(21L, "12", OffsetDateTime.now().plusMinutes(30))));
    }

    private StopEntity stop(Long id, String name, String pinyin, BigDecimal popularity) {
        StopEntity stop = new StopEntity();
        setField(stop, StopEntity.class, "id", id);
        setField(stop, StopEntity.class, "stopName", name);
        setField(stop, StopEntity.class, "stopNamePinyin", pinyin);
        setField(stop, StopEntity.class, "popularityScore", popularity);
        return stop;
    }

    private RouteStopEntity routeStop(String routeNumber) {
        RouteEntity route = route(99L, routeNumber);
        RouteStopEntity routeStop = new RouteStopEntity();
        setField(routeStop, RouteStopEntity.class, "route", route);
        return routeStop;
    }

    private RouteStopEntity routeStop(RouteEntity route, StopEntity stop) {
        RouteStopEntity routeStop = new RouteStopEntity();
        setField(routeStop, RouteStopEntity.class, "route", route);
        setField(routeStop, RouteStopEntity.class, "stop", stop);
        return routeStop;
    }

    private RouteEntity route(Long id, String routeNumber) {
        RouteEntity route = new RouteEntity();
        setField(route, RouteEntity.class, "id", id);
        setField(route, RouteEntity.class, "routeNumber", routeNumber);
        return route;
    }

    private UserEntity user(Long id, String username) {
        UserEntity user = new UserEntity();
        user.setUsername(username);
        user.setPasswordHash("hashed");
        user.setEnabled(true);
        user.setCreatedAt(OffsetDateTime.now());
        user.setUpdatedAt(OffsetDateTime.now());
        try {
            var field = UserEntity.class.getDeclaredField("id");
            field.setAccessible(true);
            field.set(user, id);
        } catch (ReflectiveOperationException ex) {
            throw new RuntimeException(ex);
        }
        return user;
    }

    private NotificationPreferenceEntity preference() {
        NotificationPreferenceEntity preference = new NotificationPreferenceEntity();
        preference.setEnabled(true);
        preference.setDndEnabled(true);
        preference.setDndStart(LocalTime.parse("22:00"));
        preference.setDndEnd(LocalTime.parse("07:00"));
        preference.setRemindBeforeMinutes(10);
        return preference;
    }

    private void setField(Object target, Class<?> type, String fieldName, Object value) {
        try {
            var field = type.getDeclaredField(fieldName);
            field.setAccessible(true);
            field.set(target, value);
        } catch (ReflectiveOperationException ex) {
            throw new RuntimeException(ex);
        }
    }
}
