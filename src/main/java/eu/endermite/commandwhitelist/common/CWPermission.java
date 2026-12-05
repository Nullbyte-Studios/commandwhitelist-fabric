package eu.endermite.commandwhitelist.common;

/**
 * Permission nodes used by CommandWhitelist.
 */
public enum CWPermission {

    ADMIN("commandwhitelist.admin"),
    RELOAD("commandwhitelist.reload"),
    BYPASS("commandwhitelist.bypass");

    private final String permission;

    CWPermission(String permission) {
        this.permission = permission;
    }

    public String permission() {
        return permission;
    }
}
