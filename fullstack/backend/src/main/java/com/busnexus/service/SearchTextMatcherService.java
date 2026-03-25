package com.busnexus.service;

import org.springframework.stereotype.Service;

import java.util.Locale;

@Service
public class SearchTextMatcherService {

    public String matchStop(String query, String stopName, String stopNamePinyin) {
        String normalizedQuery = normalize(query);
        if (normalizedQuery.isBlank()) {
            return "NONE";
        }
        if (normalize(stopName).contains(normalizedQuery)) {
            return "KEYWORD";
        }
        String normalizedPinyin = normalize(stopNamePinyin);
        if (!normalizedPinyin.isBlank() && normalizedPinyin.contains(normalizedQuery)) {
            return "PINYIN_FULL";
        }
        String initials = initials(stopNamePinyin);
        if (!initials.isBlank() && initials.contains(normalizedQuery)) {
            return "PINYIN_INITIAL";
        }
        return "NONE";
    }

    private String normalize(String value) {
        return value == null ? "" : value.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9\\p{IsAlphabetic}]", "");
    }

    private String initials(String value) {
        if (value == null || value.isBlank()) {
            return "";
        }
        String[] tokens = value.trim().toLowerCase(Locale.ROOT).split("[^a-z0-9]+");
        StringBuilder builder = new StringBuilder();
        for (String token : tokens) {
            if (!token.isBlank()) {
                builder.append(token.charAt(0));
            }
        }
        return builder.toString();
    }
}
