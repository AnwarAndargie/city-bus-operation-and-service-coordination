package com.busnexus.support;

import org.junit.platform.launcher.TestExecutionListener;
import org.junit.platform.launcher.TestIdentifier;
import org.junit.platform.launcher.TestPlan;
import org.junit.platform.launcher.listeners.TestExecutionSummary;

public class ConsoleTestExecutionListener implements TestExecutionListener {

    @Override
    public void executionFinished(TestIdentifier testIdentifier, org.junit.platform.engine.TestExecutionResult testExecutionResult) {
        if (!testIdentifier.isTest()) {
            return;
        }
        String displayName = testIdentifier.getDisplayName();
        switch (testExecutionResult.getStatus()) {
            case SUCCESSFUL -> System.out.println("[PASS] " + displayName);
            case FAILED -> {
                System.out.println("[FAIL] " + displayName);
                testExecutionResult.getThrowable().ifPresent(throwable -> System.out.println("        Reason: " + throwable.getMessage()));
            }
            case ABORTED -> {
                System.out.println("[FAIL] " + displayName);
                testExecutionResult.getThrowable().ifPresent(throwable -> System.out.println("        Reason: " + throwable.getMessage()));
            }
        }
    }
}
