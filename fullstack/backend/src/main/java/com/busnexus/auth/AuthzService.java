package com.busnexus.auth;

import com.busnexus.common.AppException;
import com.busnexus.common.ErrorCode;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class AuthzService {

    public CurrentUser requireAuth() {
        CurrentUser currentUser = AuthContext.get();
        if (currentUser == null) {
            throw new AppException(HttpStatus.UNAUTHORIZED, ErrorCode.AUTH_FAILED, "Authentication required");
        }
        return currentUser;
    }

    public CurrentUser requireRole(String role) {
        CurrentUser currentUser = requireAuth();
        if (!currentUser.hasRole(role)) {
            throw new AppException(HttpStatus.FORBIDDEN, ErrorCode.FORBIDDEN, "Access denied");
        }
        return currentUser;
    }

    public CurrentUser requireAnyRole(String... roles) {
        CurrentUser currentUser = requireAuth();
        for (String role : roles) {
            if (currentUser.hasRole(role)) {
                return currentUser;
            }
        }
        throw new AppException(HttpStatus.FORBIDDEN, ErrorCode.FORBIDDEN, "Access denied");
    }
}
