package com.busnexus.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;

@Entity
@Table(name = "sorting_rule_weights", schema = "busnexus")
public class SortingRuleWeightEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "frequency_priority_weight", nullable = false)
    private BigDecimal frequencyPriorityWeight;
    @Column(name = "stop_popularity_weight", nullable = false)
    private BigDecimal stopPopularityWeight;
    @Column(name = "version_comment")
    private String versionComment;
    @Column(nullable = false)
    private boolean active;

    public Long getId() { return id; }
    public BigDecimal getFrequencyPriorityWeight() { return frequencyPriorityWeight; }
    public void setFrequencyPriorityWeight(BigDecimal frequencyPriorityWeight) { this.frequencyPriorityWeight = frequencyPriorityWeight; }
    public BigDecimal getStopPopularityWeight() { return stopPopularityWeight; }
    public void setStopPopularityWeight(BigDecimal stopPopularityWeight) { this.stopPopularityWeight = stopPopularityWeight; }
    public String getVersionComment() { return versionComment; }
    public void setVersionComment(String versionComment) { this.versionComment = versionComment; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
