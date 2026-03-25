package com.busnexus.entity;

import jakarta.persistence.*;

import java.time.LocalTime;

@Entity
@Table(name = "notification_preferences", schema = "busnexus")
public class NotificationPreferenceEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private UserEntity user;
    @Column(nullable = false)
    private boolean enabled;
    @Column(name = "dnd_enabled", nullable = false)
    private boolean dndEnabled;
    @Column(name = "dnd_start", nullable = false)
    private LocalTime dndStart;
    @Column(name = "dnd_end", nullable = false)
    private LocalTime dndEnd;
    @Column(name = "remind_before_minutes", nullable = false)
    private int remindBeforeMinutes;
    public Long getId() { return id; }
    public UserEntity getUser() { return user; }
    public void setUser(UserEntity user) { this.user = user; }
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public boolean isDndEnabled() { return dndEnabled; }
    public void setDndEnabled(boolean dndEnabled) { this.dndEnabled = dndEnabled; }
    public LocalTime getDndStart() { return dndStart; }
    public void setDndStart(LocalTime dndStart) { this.dndStart = dndStart; }
    public LocalTime getDndEnd() { return dndEnd; }
    public void setDndEnd(LocalTime dndEnd) { this.dndEnd = dndEnd; }
    public int getRemindBeforeMinutes() { return remindBeforeMinutes; }
    public void setRemindBeforeMinutes(int remindBeforeMinutes) { this.remindBeforeMinutes = remindBeforeMinutes; }
}
