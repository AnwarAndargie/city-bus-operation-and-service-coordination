package com.busnexus.entity;

import jakarta.persistence.*;

import java.time.OffsetDateTime;

@Entity
@Table(name = "reservations", schema = "busnexus")
public class ReservationEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "stop_id", nullable = false)
    private StopEntity stop;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "route_id")
    private RouteEntity route;

    @Column(name = "scheduled_start_time", nullable = false)
    private OffsetDateTime scheduledStartTime;

    @Column(nullable = false)
    private String status;

    @Column(name = "reminder_queued_at")
    private OffsetDateTime reminderQueuedAt;

    @Column(name = "missed_checkin_notified", nullable = false)
    private boolean missedCheckinNotified;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    public Long getId() { return id; }
    public UserEntity getUser() { return user; }
    public void setUser(UserEntity user) { this.user = user; }
    public StopEntity getStop() { return stop; }
    public void setStop(StopEntity stop) { this.stop = stop; }
    public RouteEntity getRoute() { return route; }
    public void setRoute(RouteEntity route) { this.route = route; }
    public OffsetDateTime getScheduledStartTime() { return scheduledStartTime; }
    public void setScheduledStartTime(OffsetDateTime scheduledStartTime) { this.scheduledStartTime = scheduledStartTime; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public OffsetDateTime getReminderQueuedAt() { return reminderQueuedAt; }
    public void setReminderQueuedAt(OffsetDateTime reminderQueuedAt) { this.reminderQueuedAt = reminderQueuedAt; }
    public boolean isMissedCheckinNotified() { return missedCheckinNotified; }
    public void setMissedCheckinNotified(boolean missedCheckinNotified) { this.missedCheckinNotified = missedCheckinNotified; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; }
}
