package com.busnexus.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "field_dictionaries", schema = "busnexus")
public class FieldDictionaryEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "dictionary_type", nullable = false)
    private String dictionaryType;
    @Column(name = "dictionary_key", nullable = false)
    private String dictionaryKey;
    @Column(name = "dictionary_value", nullable = false)
    private String dictionaryValue;
    @Column(nullable = false)
    private boolean enabled;

    public Long getId() { return id; }
    public String getDictionaryType() { return dictionaryType; }
    public void setDictionaryType(String dictionaryType) { this.dictionaryType = dictionaryType; }
    public String getDictionaryKey() { return dictionaryKey; }
    public void setDictionaryKey(String dictionaryKey) { this.dictionaryKey = dictionaryKey; }
    public String getDictionaryValue() { return dictionaryValue; }
    public void setDictionaryValue(String dictionaryValue) { this.dictionaryValue = dictionaryValue; }
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
}
