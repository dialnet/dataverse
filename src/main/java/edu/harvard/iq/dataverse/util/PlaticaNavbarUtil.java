package edu.harvard.iq.dataverse.util;

import edu.harvard.iq.dataverse.authorization.DataverseRole;
import edu.harvard.iq.dataverse.authorization.RoleAssignee;
import edu.harvard.iq.dataverse.authorization.groups.Group;
import edu.harvard.iq.dataverse.authorization.groups.impl.explicit.ExplicitGroup;
import edu.harvard.iq.dataverse.settings.JvmSettings;
import edu.harvard.iq.dataverse.util.json.JsonUtil;
import jakarta.json.JsonArrayBuilder;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Configuration for the PLATICA common header widget ({@code <navbar-root>}), which replaces the right
 * section of the navbar (language selector, login and account menu) when its script URL is configured.
 *
 * The Keycloak location used by the browser to obtain the widget's access token is derived from the
 * existing OIDC provider setting ({@code dataverse.auth.oidc.auth-server-url}), so only the public
 * client id has to be configured separately.
 */
public final class PlaticaNavbarUtil {

    static final String DEFAULT_PROFILE_URL = "https://platica-web-pre.rediris.es/es/mi-cuenta";
    static final String DEFAULT_MANAGE_USERS_URL = "/dashboard-users.xhtml";
    // Same default as DataverseSession uses for the locale cookie
    static final String DEFAULT_LOCALE_COOKIE_NAME = "ui_locale";
    private static final String REALMS_SEGMENT = "/realms/";

    private PlaticaNavbarUtil() {
    }

    /**
     * Keycloak server base URL and realm name, e.g. {@code https://auth.example.org} and {@code platica}.
     */
    public record KeycloakLocation(String url, String realm) {
    }

    public static Optional<String> getNavbarScriptUrl() {
        return nonBlank(JvmSettings.UI_PLATICA_NAVBAR_SCRIPT_URL.lookupOptional());
    }

    /**
     * Whether the Permissions page's "Roles" panel lists only custom roles (e.g. the PLATICA ones), hiding Dataverse's
     * built-in roles. Roles created later are custom too, so they are listed without further configuration.
     */
    public static boolean isHideBuiltinRoles() {
        return JvmSettings.UI_PLATICA_HIDE_BUILTIN_ROLES.lookupOptional(Boolean.class).orElse(false);
    }

    /**
     * Keeps only custom roles (roles with an owner collection), dropping Dataverse's built-in ones, in the same order.
     */
    public static List<DataverseRole> withoutBuiltinRoles(Collection<DataverseRole> roles) {
        return roles.stream().filter(role -> role.getOwner() != null).collect(Collectors.toList());
    }

    /**
     * Whether the "Assign Roles to Users/Groups" dialog offers only users and explicit groups (e.g. the ones mirrored
     * from Keycloak), hiding the global groups: {@code :authenticated-users} and {@code :AllUsers}, which contain the
     * users of every institution, and the IP and e-mail-domain groups.
     */
    public static boolean isHideGlobalGroups() {
        return JvmSettings.UI_PLATICA_HIDE_GLOBAL_GROUPS.lookupOptional(Boolean.class).orElse(false);
    }

    /**
     * A global group is any group other than an explicit group (users are not groups).
     */
    public static boolean isGlobalGroup(RoleAssignee assignee) {
        return assignee instanceof Group && !(assignee instanceof ExplicitGroup);
    }

    /**
     * Keeps users and explicit groups, dropping global groups, in the same order.
     */
    public static List<RoleAssignee> withoutGlobalGroups(Collection<? extends RoleAssignee> assignees) {
        return assignees.stream().filter(assignee -> !isGlobalGroup(assignee)).collect(Collectors.toList());
    }

    /**
     * Whether the role given to whoever creates a dataset in the collection is always the built-in Contributor role:
     * the question is hidden in the Permissions page and in its "Edit Access" dialog, and saving the dialog applies
     * Contributor.
     */
    public static boolean isLockDefaultContributorRole() {
        return JvmSettings.UI_PLATICA_LOCK_DEFAULT_CONTRIBUTOR_ROLE.lookupOptional(Boolean.class).orElse(false);
    }

    /**
     * The default contributor role to save from the "Edit Access" dialog: Contributor when the choice is locked
     * (whatever was submitted), otherwise the selected one.
     */
    public static String defaultContributorRoleToSave(boolean locked, String selectedAlias) {
        return locked ? DataverseRole.EDITOR : selectedAlias;
    }

    public static boolean isNavbarEnabled() {
        return getNavbarScriptUrl().isPresent();
    }

    public static String getProfileUrl() {
        return nonBlank(JvmSettings.UI_PLATICA_PROFILE_URL.lookupOptional()).orElse(DEFAULT_PROFILE_URL);
    }

    /**
     * Target of the Dashboard's "Manage Users" button: the configured URL (e.g. PLATICA's central administration),
     * or Dataverse's own users page if none is configured.
     */
    public static String getManageUsersUrl() {
        return nonBlank(JvmSettings.UI_PLATICA_MANAGE_USERS_URL.lookupOptional()).orElse(DEFAULT_MANAGE_USERS_URL);
    }

    /**
     * Whether users are managed outside Dataverse (a "Manage Users" URL is configured), in which case Dataverse's own
     * users page ({@code /dashboard-users.xhtml}) is blocked.
     */
    public static boolean isManageUsersExternal() {
        return nonBlank(JvmSettings.UI_PLATICA_MANAGE_USERS_URL.lookupOptional()).isPresent();
    }

    public static Optional<String> getKeycloakClientId() {
        return nonBlank(JvmSettings.UI_PLATICA_KEYCLOAK_CLIENT_ID.lookupOptional());
    }

    public static Optional<KeycloakLocation> getKeycloakLocation() {
        return nonBlank(JvmSettings.OIDC_AUTH_SERVER_URL.lookupOptional())
                .flatMap(PlaticaNavbarUtil::parseAuthServerUrl);
    }

    public static String getLocaleCookieName() {
        return nonBlank(JvmSettings.UI_LOCALE_COOKIE_NAME.lookupOptional()).orElse(DEFAULT_LOCALE_COOKIE_NAME);
    }

    public static Optional<String> getLocaleCookieDomain() {
        return nonBlank(JvmSettings.UI_LOCALE_COOKIE_DOMAIN.lookupOptional());
    }

    /**
     * Splits an OIDC issuer URL like {@code https://auth.example.org/realms/platica/} into the Keycloak
     * base URL and the realm name. Returns empty if the URL does not follow the Keycloak layout.
     */
    static Optional<KeycloakLocation> parseAuthServerUrl(String authServerUrl) {
        if (authServerUrl == null) {
            return Optional.empty();
        }
        String trimmed = authServerUrl.trim().replaceAll("/+$", "");
        int index = trimmed.lastIndexOf(REALMS_SEGMENT);
        if (index <= 0) {
            return Optional.empty();
        }
        String url = trimmed.substring(0, index);
        String realm = trimmed.substring(index + REALMS_SEGMENT.length());
        if (realm.isEmpty() || realm.contains("/")) {
            return Optional.empty();
        }
        return Optional.of(new KeycloakLocation(url, realm));
    }

    /**
     * One entry of the widget's profile menu. {@code icon} is a Heroicons outline name supported by the
     * widget (e.g. {@code eye}, {@code document-text}, {@code squares-2x2}). External items open in a new tab.
     */
    public record MenuItem(String id, String label, String icon, String url, boolean external) {
    }

    /**
     * Serializes menu items in the widget's {@code menu-items} format. They all go in the "custom" group,
     * like the items OpenCDMP adds.
     */
    public static String toMenuItemsJson(List<MenuItem> items) {
        JsonArrayBuilder array = JsonUtil.createArrayBuilder();
        for (MenuItem item : items) {
            array.add(JsonUtil.createObjectBuilder()
                    .add("id", item.id())
                    .add("label", item.label())
                    .add("icon", item.icon())
                    .add("url", item.url())
                    .add("isExternal", item.external())
                    .add("group", "custom"));
        }
        return array.build().toString();
    }

    /**
     * Serializes the configured locales (e.g. {@code es -> Español}) in the widget's {@code languages} format:
     * the upper-case code as label and the lower-case code as value, as OpenCDMP does.
     */
    public static String toLanguagesJson(Map<String, String> configuredLocales) {
        JsonArrayBuilder array = JsonUtil.createArrayBuilder();
        for (String code : configuredLocales.keySet()) {
            array.add(JsonUtil.createObjectBuilder()
                    .add("label", code.toUpperCase(Locale.ROOT))
                    .add("value", code.toLowerCase(Locale.ROOT)));
        }
        return array.build().toString();
    }

    static Optional<String> nonBlank(Optional<String> value) {
        return value.map(String::trim).filter(s -> !s.isEmpty());
    }
}
