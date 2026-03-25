package com.busnexus.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "cleaning_rules", schema = "busnexus")
public class CleaningRuleEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "rule_code", nullable = false, unique = true)
    private String ruleCode;
    @Column(name = "field_name", nullable = false)
    private String fieldName;
    @Column(name = "rule_expression", nullable = false)
    private String ruleExpression;
    @Column(nullable = false)
    private boolean enabled;

    public Long getId() { return id; }
    public String getRuleCode() { return ruleCode; }
    public String getFieldName() { return fieldName; }
    public String getRuleExpression() { return ruleExpression; }
    public void setRuleExpression(String ruleExpression) { this.ruleExpression = ruleExpression; }
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
}
