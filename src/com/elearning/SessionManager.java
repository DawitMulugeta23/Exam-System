package com.elearning;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

public class SessionManager {
    private static SessionManager instance;
    private User currentUser;
    private LocalDateTime loginTime;
    private String sessionId;
    private Map<String, Object> sessionData;
    
    private SessionManager() {
        sessionData = new HashMap<>();
    }
    
    public static SessionManager getInstance() {
        if (instance == null) {
            instance = new SessionManager();
        }
        return instance;
    }
    
    public void startSession(User user) {
        this.currentUser = user;
        this.loginTime = LocalDateTime.now();
        this.sessionId = generateSessionId();
        sessionData.clear();
    }
    
    public void endSession() {
        this.currentUser = null;
        this.loginTime = null;
        this.sessionId = null;
        sessionData.clear();
    }
    
    public User getCurrentUser() {
        return currentUser;
    }
    
    public String getUserType() {
        return currentUser != null ? currentUser.getUserType() : null;
    }
    
    public int getUserId() {
        return currentUser != null ? currentUser.getUserId() : -1;
    }
    
    public boolean isLoggedIn() {
        return currentUser != null;
    }
    
    public void setSessionData(String key, Object value) {
        sessionData.put(key, value);
    }
    
    public Object getSessionData(String key) {
        return sessionData.get(key);
    }
    
    private String generateSessionId() {
        return java.util.UUID.randomUUID().toString();
    }
}