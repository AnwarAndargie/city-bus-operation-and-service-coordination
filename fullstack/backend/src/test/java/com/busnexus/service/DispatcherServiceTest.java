package com.busnexus.service;

import com.busnexus.auth.AuthzService;
import com.busnexus.auth.CurrentUser;
import com.busnexus.dto.dispatcher.TaskDecisionRequest;
import com.busnexus.repository.TaskRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DispatcherServiceTest {

    @Mock private AuthzService authzService;
    @Mock private TaskRepository taskRepository;
    @Mock private TaskWorkflowService taskWorkflowService;

    private DispatcherService dispatcherService;

    @BeforeEach
    void setUp() {
        dispatcherService = new DispatcherService(authzService, taskRepository, taskWorkflowService);
        when(authzService.requireRole("DISPATCHER")).thenReturn(new CurrentUser(2L, "dispatcher01", Set.of("DISPATCHER"), "t"));
    }

    @Test
    void approveShouldTransitionTaskState() {
        dispatcherService.approve(1L, new TaskDecisionRequest("ok"));
        verify(taskWorkflowService, times(1)).applyDecision(eq(1L), eq(2L), eq("APPROVE"), eq("ok"), any());
    }
}
