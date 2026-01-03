package com.elearning;

public class Admin extends User {
    private String adminLevel;
    private String department;
    private String permissions;
    
    public Admin() {
        super();
    }
    
    public Admin(int userId, String username, String email, String firstName, 
                 String lastName, String adminLevel, String department) {
        super(userId, username, email, firstName, lastName, "admin");
        this.adminLevel = adminLevel;
        this.department = department;
    }
    
    // Getters and Setters
    public String getAdminLevel() { return adminLevel; }
    public void setAdminLevel(String adminLevel) { this.adminLevel = adminLevel; }
    
    public String getDepartment() { return department; }
    public void setDepartment(String department) { this.department = department; }
    
    public String getPermissions() { return permissions; }
    public void setPermissions(String permissions) { this.permissions = permissions; }
    
    // Admin-specific methods
    public boolean hasPermission(String permission) {
        if (permissions == null) return false;
        return permissions.contains(permission);
    }
    
    public boolean canManageUsers() {
        return hasPermission("MANAGE_USERS") || 
               adminLevel.equals("SUPER_ADMIN") || 
               adminLevel.equals("ADMIN");
    }
    
    public boolean canManageSystem() {
        return hasPermission("MANAGE_SYSTEM") || 
               adminLevel.equals("SUPER_ADMIN");
    }
    
    public boolean canViewReports() {
        return hasPermission("VIEW_REPORTS") || 
               adminLevel.equals("SUPER_ADMIN") || 
               adminLevel.equals("ADMIN");
    }
}