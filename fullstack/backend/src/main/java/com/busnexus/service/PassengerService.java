package com.busnexus.service;

import com.busnexus.auth.AuthzService;
import com.busnexus.common.AppException;
import com.busnexus.common.ErrorCode;
import com.busnexus.common.PageResponse;
import com.busnexus.dto.passenger.*;
import com.busnexus.entity.MessageEntity;
import com.busnexus.entity.NotificationPreferenceEntity;
import com.busnexus.entity.ReservationEntity;
import com.busnexus.entity.RouteEntity;
import com.busnexus.entity.StopEntity;
import com.busnexus.repository.*;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.*;

@Service
public class PassengerService {

    private final AuthzService authzService;
    private final StopRepository stopRepository;
    private final RouteRepository routeRepository;
    private final RouteStopRepository routeStopRepository;
    private final SortingRuleWeightRepository sortingRuleWeightRepository;
    private final NotificationPreferenceRepository notificationPreferenceRepository;
    private final UserRepository userRepository;
    private final MessageRepository messageRepository;
    private final ReservationRepository reservationRepository;
    private final NotificationService notificationService;
    private final SearchScoringService searchScoringService;
    private final SearchTextMatcherService searchTextMatcherService;

    public PassengerService(AuthzService authzService,
                            StopRepository stopRepository,
                            RouteRepository routeRepository,
                            RouteStopRepository routeStopRepository,
                            SortingRuleWeightRepository sortingRuleWeightRepository,
                            NotificationPreferenceRepository notificationPreferenceRepository,
                            UserRepository userRepository,
                            MessageRepository messageRepository,
                            ReservationRepository reservationRepository,
                            NotificationService notificationService,
                            SearchScoringService searchScoringService,
                            SearchTextMatcherService searchTextMatcherService) {
        this.authzService = authzService;
        this.stopRepository = stopRepository;
        this.routeRepository = routeRepository;
        this.routeStopRepository = routeStopRepository;
        this.sortingRuleWeightRepository = sortingRuleWeightRepository;
        this.notificationPreferenceRepository = notificationPreferenceRepository;
        this.userRepository = userRepository;
        this.messageRepository = messageRepository;
        this.reservationRepository = reservationRepository;
        this.notificationService = notificationService;
        this.searchScoringService = searchScoringService;
        this.searchTextMatcherService = searchTextMatcherService;
    }

    public List<SearchSuggestionResponse> suggestions(String q, int limit) {
        authzService.requireRole("PASSENGER");
        List<SearchSuggestionResponse> suggestions = new ArrayList<>();
        stopRepository.findAll().stream()
                .map(stop -> new AbstractMap.SimpleEntry<>(stop, searchTextMatcherService.matchStop(q, stop.getStopName(), stop.getStopNamePinyin())))
                .filter(entry -> !"NONE".equals(entry.getValue()))
                .limit(limit)
                .forEach(entry -> suggestions.add(new SearchSuggestionResponse("STOP", entry.getKey().getId(), entry.getKey().getStopName(), entry.getValue())));
        if (suggestions.size() < limit) {
            routeRepository.findByRouteNumberContainingIgnoreCase(q).stream()
                    .limit(limit - suggestions.size())
                    .forEach(route -> suggestions.add(new SearchSuggestionResponse("ROUTE", route.getId(), route.getRouteNumber(), "ROUTE_NUMBER")));
        }
        return suggestions;
    }

    @Transactional(readOnly = true)
    public PageResponse<SearchResultItem> search(String q, int page, int size) {
        authzService.requireRole("PASSENGER");
        var weights = sortingRuleWeightRepository.findByActiveTrueOrderByIdDesc();
        BigDecimal frequencyWeight = weights.isEmpty() ? new BigDecimal("0.6") : weights.get(0).getFrequencyPriorityWeight();
        BigDecimal popularityWeight = weights.isEmpty() ? new BigDecimal("0.4") : weights.get(0).getStopPopularityWeight();

        List<StopEntity> all = new ArrayList<>(stopRepository.findAll().stream()
                .filter(stop -> !"NONE".equals(searchTextMatcherService.matchStop(q, stop.getStopName(), stop.getStopNamePinyin())))
                .toList());
        routeRepository.findByRouteNumberContainingIgnoreCase(q).stream()
                .flatMap(route -> routeStopRepository.findByRoute_Id(route.getId()).stream())
                .map(routeStop -> routeStop.getStop())
                .forEach(all::add);
        Map<Long, SearchResultItem> dedup = new LinkedHashMap<>();
        for (StopEntity stop : all) {
            var routeNumbers = routeStopRepository.findByStop_Id(stop.getId()).stream()
                    .map(rs -> rs.getRoute().getRouteNumber())
                    .distinct()
                    .toList();
            BigDecimal frequencyPriority = routeNumbers.isEmpty() ? BigDecimal.ZERO : BigDecimal.valueOf(Math.min(1.0, routeNumbers.size() / 10.0));
            BigDecimal stopPopularity = stop.getPopularityScore();
            BigDecimal finalScore = searchScoringService.calculateFinalScore(frequencyPriority, stopPopularity, frequencyWeight, popularityWeight);
            dedup.put(stop.getId(), new SearchResultItem(stop.getId(), stop.getStopName(), routeNumbers, frequencyPriority, stopPopularity, finalScore));
        }
        List<SearchResultItem> sorted = dedup.values().stream()
                .sorted(Comparator.comparing(SearchResultItem::finalScore).reversed())
                .toList();

        int start = Math.max(0, (page - 1) * size);
        int end = Math.min(sorted.size(), start + size);
        List<SearchResultItem> items = start >= sorted.size() ? List.of() : sorted.subList(start, end);

        int totalPages = (int) Math.ceil(sorted.size() / (double) size);
        return new PageResponse<>(items, page, size, sorted.size(), totalPages);
    }

    @Transactional
    public NotificationPreferenceResponse getPreference() {
        Long userId = authzService.requireRole("PASSENGER").id();
        NotificationPreferenceEntity pref = notificationPreferenceRepository.findByUser_Id(userId)
                .orElseGet(() -> createDefaultPreference(userId));
        return toPreferenceResponse(pref);
    }

    @Transactional
    public NotificationPreferenceResponse updatePreference(NotificationPreferenceRequest request) {
        Long userId = authzService.requireRole("PASSENGER").id();
        NotificationPreferenceEntity pref = notificationPreferenceRepository.findByUser_Id(userId)
                .orElseGet(() -> createDefaultPreference(userId));
        pref.setEnabled(request.enabled());
        pref.setDndEnabled(request.dndEnabled());
        pref.setDndStart(parseTime(request.dndStart(), "dndStart"));
        pref.setDndEnd(parseTime(request.dndEnd(), "dndEnd"));
        pref.setRemindBeforeMinutes(request.remindBeforeMinutes());
        return toPreferenceResponse(notificationPreferenceRepository.save(pref));
    }

    @Transactional
    public ReservationResponse createReservation(CreateReservationRequest request) {
        Long userId = authzService.requireRole("PASSENGER").id();
        StopEntity stop = stopRepository.findById(request.stopId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, "Stop not found"));
        RouteEntity route = routeRepository.findByRouteNumberIgnoreCase(request.routeNumber())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, "Route not found"));
        boolean routeMatchesStop = routeStopRepository.findByRoute_Id(route.getId()).stream()
                .anyMatch(routeStop -> Objects.equals(routeStop.getStop().getId(), stop.getId()));
        if (!routeMatchesStop) {
            throw new AppException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR, "Selected route does not serve the stop");
        }
        ReservationEntity reservation = new ReservationEntity();
        reservation.setUser(userRepository.findById(userId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, "User not found")));
        reservation.setStop(stop);
        reservation.setRoute(route);
        reservation.setScheduledStartTime(request.scheduledStartTime());
        reservation.setStatus("RESERVED");
        reservation.setMissedCheckinNotified(false);
        reservation.setCreatedAt(OffsetDateTime.now());
        reservation.setUpdatedAt(OffsetDateTime.now());
        ReservationEntity saved = reservationRepository.save(reservation);
        notificationService.queueTemplateNotification(userId, "RESERVATION_SUCCESS", "RESERVATION_CREATED",
                Map.of("routeNumber", route.getRouteNumber(), "stopName", stop.getStopName()), OffsetDateTime.now(), "reservation-create");
        return toReservation(saved);
    }

    @Transactional(readOnly = true)
    public PageResponse<ReservationResponse> reservations(int page, int size) {
        Long userId = authzService.requireRole("PASSENGER").id();
        var data = reservationRepository.findByUser_IdOrderByCreatedAtDesc(userId, PageRequest.of(page - 1, size));
        return new PageResponse<>(data.getContent().stream().map(this::toReservation).toList(), page, size, data.getTotalElements(), data.getTotalPages());
    }

    @Transactional(readOnly = true)
    public PageResponse<MessageItemResponse> messages(String status, int page, int size) {
        Long userId = authzService.requireRole("PASSENGER").id();
        var pageable = PageRequest.of(page - 1, size);
        var data = (status == null || status.isBlank())
                ? messageRepository.findByUser_Id(userId, pageable)
                : messageRepository.findByUser_IdAndStatus(userId, status, pageable);
        List<MessageItemResponse> items = data.getContent().stream().map(this::toMessageItem).toList();
        return new PageResponse<>(items, page, size, data.getTotalElements(), data.getTotalPages());
    }

    @Transactional
    public void markRead(Long messageId) {
        Long userId = authzService.requireRole("PASSENGER").id();
        MessageEntity message = messageRepository.findById(messageId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, "Message not found"));
        if (!Objects.equals(message.getUser().getId(), userId)) {
            throw new AppException(HttpStatus.FORBIDDEN, ErrorCode.FORBIDDEN, "Access denied");
        }
        message.setStatus("READ");
        message.setReadAt(OffsetDateTime.now());
        messageRepository.save(message);
    }

    private NotificationPreferenceEntity createDefaultPreference(Long userId) {
        NotificationPreferenceEntity entity = new NotificationPreferenceEntity();
        entity.setUser(userRepository.findById(userId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, "User not found")));
        entity.setEnabled(true);
        entity.setDndEnabled(true);
        entity.setDndStart(LocalTime.parse("22:00"));
        entity.setDndEnd(LocalTime.parse("07:00"));
        entity.setRemindBeforeMinutes(10);
        return notificationPreferenceRepository.save(entity);
    }

    private NotificationPreferenceResponse toPreferenceResponse(NotificationPreferenceEntity pref) {
        return new NotificationPreferenceResponse(
                pref.isEnabled(),
                pref.isDndEnabled(),
                pref.getDndStart().toString(),
                pref.getDndEnd().toString(),
                pref.getRemindBeforeMinutes()
        );
    }

    private LocalTime parseTime(String value, String fieldName) {
        try {
            return LocalTime.parse(value);
        } catch (DateTimeParseException ex) {
            throw new AppException(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR, fieldName + " must use HH:mm format");
        }
    }

    private ReservationResponse toReservation(ReservationEntity reservation) {
        return new ReservationResponse(
                reservation.getId(),
                reservation.getStop().getId(),
                reservation.getStop().getStopName(),
                reservation.getRoute().getRouteNumber(),
                reservation.getScheduledStartTime(),
                reservation.getStatus(),
                reservation.getCreatedAt()
        );
    }

    private MessageItemResponse toMessageItem(MessageEntity msg) {
        return new MessageItemResponse(msg.getId(), msg.getTitle(), desensitize(msg.getContent(), msg.getSensitivityLevel()),
                msg.getSensitivityLevel(), msg.getStatus(), msg.getEventType(), msg.getCreatedAt(), msg.getReadAt());
    }

    private String desensitize(String content, String sensitivityLevel) {
        if ("HIGH".equalsIgnoreCase(sensitivityLevel)) {
            return "***";
        }
        if ("MEDIUM".equalsIgnoreCase(sensitivityLevel) && content.length() > 6) {
            return content.substring(0, 3) + "***";
        }
        return content;
    }
}
