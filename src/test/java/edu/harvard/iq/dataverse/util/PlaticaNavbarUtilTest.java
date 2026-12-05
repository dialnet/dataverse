package edu.harvard.iq.dataverse.util;

import edu.harvard.iq.dataverse.Dataverse;
import edu.harvard.iq.dataverse.authorization.DataverseRole;
import edu.harvard.iq.dataverse.authorization.RoleAssignee;
import edu.harvard.iq.dataverse.authorization.groups.impl.builtin.AllUsers;
import edu.harvard.iq.dataverse.authorization.groups.impl.builtin.AuthenticatedUsers;
import edu.harvard.iq.dataverse.authorization.groups.impl.explicit.ExplicitGroup;
import edu.harvard.iq.dataverse.authorization.users.AuthenticatedUser;
import edu.harvard.iq.dataverse.settings.JvmSettings;
import edu.harvard.iq.dataverse.util.PlaticaNavbarUtil.KeycloakLocation;
import edu.harvard.iq.dataverse.util.PlaticaNavbarUtil.MenuItem;
import edu.harvard.iq.dataverse.util.json.JsonUtil;
import edu.harvard.iq.dataverse.util.testing.JvmSetting;
import edu.harvard.iq.dataverse.util.testing.LocalJvmSettings;
import jakarta.json.JsonArray;
import jakarta.json.JsonObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Lookups are only tested with {@link JvmSetting} (system properties), which take precedence over other
 * config sources such as a local {@code .env} file, so the results don't depend on the developer's setup.
 * Default handling is tested through the pure helpers instead of the live configuration.
 */
@LocalJvmSettings
class PlaticaNavbarUtilTest {

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "\t\n"})
    void nonBlankTreatsBlankAsMissing(String value) {
        assertTrue(PlaticaNavbarUtil.nonBlank(Optional.of(value)).isEmpty());
        assertTrue(PlaticaNavbarUtil.nonBlank(Optional.empty()).isEmpty());
    }

    @Test
    void nonBlankTrimsValues() {
        assertEquals(Optional.of("dataverse-client-public"), PlaticaNavbarUtil.nonBlank(Optional.of("  dataverse-client-public ")));
    }

    @Test
    void defaultsAreThePreValues() {
        assertEquals("https://platica-web-pre.rediris.es/es/mi-cuenta", PlaticaNavbarUtil.DEFAULT_PROFILE_URL);
        // Must stay in line with the default used by DataverseSession for the locale cookie
        assertEquals("ui_locale", PlaticaNavbarUtil.DEFAULT_LOCALE_COOKIE_NAME);
    }

    @Test
    @JvmSetting(key = JvmSettings.UI_PLATICA_NAVBAR_SCRIPT_URL, value = "   ")
    void navbarIsDisabledWhenScriptUrlIsBlank() {
        assertFalse(PlaticaNavbarUtil.isNavbarEnabled());
    }

    @Test
    @JvmSetting(key = JvmSettings.UI_PLATICA_NAVBAR_SCRIPT_URL, value = " https://web.example.org/sas/core-navbar/v1.0.0/shared-navbar.esm.js ")
    void navbarIsEnabledAndScriptUrlIsTrimmed() {
        assertTrue(PlaticaNavbarUtil.isNavbarEnabled());
        assertEquals(Optional.of("https://web.example.org/sas/core-navbar/v1.0.0/shared-navbar.esm.js"),
                PlaticaNavbarUtil.getNavbarScriptUrl());
    }

    @Test
    @JvmSetting(key = JvmSettings.UI_PLATICA_PROFILE_URL, value = "   ")
    void blankProfileUrlFallsBackToDefault() {
        assertEquals(PlaticaNavbarUtil.DEFAULT_PROFILE_URL, PlaticaNavbarUtil.getProfileUrl());
    }

    @Test
    @JvmSetting(key = JvmSettings.UI_PLATICA_PROFILE_URL, value = "https://web.example.org/en/my-account")
    void profileUrlCanBeOverridden() {
        assertEquals("https://web.example.org/en/my-account", PlaticaNavbarUtil.getProfileUrl());
    }

    @Test
    @JvmSetting(key = JvmSettings.UI_PLATICA_KEYCLOAK_CLIENT_ID, value = "dataverse-client-public")
    void keycloakClientIdIsRead() {
        assertEquals(Optional.of("dataverse-client-public"), PlaticaNavbarUtil.getKeycloakClientId());
    }

    @Test
    @JvmSetting(key = JvmSettings.OIDC_AUTH_SERVER_URL, value = "https://auth.example.org/realms/platica")
    void keycloakLocationIsDerivedFromOidcSetting() {
        assertEquals(Optional.of(new KeycloakLocation("https://auth.example.org", "platica")),
                PlaticaNavbarUtil.getKeycloakLocation());
    }

    @Test
    @JvmSetting(key = JvmSettings.OIDC_AUTH_SERVER_URL, value = "https://auth.example.org/not-keycloak")
    void keycloakLocationIsEmptyForNonKeycloakOidcSetting() {
        assertTrue(PlaticaNavbarUtil.getKeycloakLocation().isEmpty());
    }

    @Test
    void parseAuthServerUrlHandlesTrailingSlashAndContextPath() {
        assertEquals(Optional.of(new KeycloakLocation("https://auth.example.org", "platica")),
                PlaticaNavbarUtil.parseAuthServerUrl("https://auth.example.org/realms/platica/"));
        assertEquals(Optional.of(new KeycloakLocation("https://auth.example.org/auth", "test")),
                PlaticaNavbarUtil.parseAuthServerUrl("https://auth.example.org/auth/realms/test"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "https://auth.example.org", "https://auth.example.org/realms/",
            "/realms/platica", "https://auth.example.org/realms/platica/protocol"})
    void parseAuthServerUrlRejectsNonKeycloakUrls(String url) {
        assertTrue(PlaticaNavbarUtil.parseAuthServerUrl(url).isEmpty());
    }

    @Test
    void parseAuthServerUrlRejectsNull() {
        assertTrue(PlaticaNavbarUtil.parseAuthServerUrl(null).isEmpty());
    }

    @Test
    @JvmSetting(key = JvmSettings.UI_LOCALE_COOKIE_NAME, value = "PLATICA_lang")
    @JvmSetting(key = JvmSettings.UI_LOCALE_COOKIE_DOMAIN, value = ".rediris.es")
    void localeCookieSettingsAreRead() {
        assertEquals("PLATICA_lang", PlaticaNavbarUtil.getLocaleCookieName());
        assertEquals(Optional.of(".rediris.es"), PlaticaNavbarUtil.getLocaleCookieDomain());
    }

    @Test
    void menuItemsJsonUsesWidgetFormat() {
        String json = PlaticaNavbarUtil.toMenuItemsJson(List.of(
                new MenuItem("profile", "View profile", "eye", "https://web.example.org/es/mi-cuenta", true),
                new MenuItem("my-data", "My \"Data\"", "document-text", "/dataverseuser.xhtml?selectTab=dataRelatedToMe", false)));

        JsonArray items = JsonUtil.getJsonArray(json);
        assertEquals(2, items.size());

        JsonObject profile = items.getJsonObject(0);
        assertEquals("profile", profile.getString("id"));
        assertEquals("View profile", profile.getString("label"));
        assertEquals("eye", profile.getString("icon"));
        assertEquals("https://web.example.org/es/mi-cuenta", profile.getString("url"));
        assertTrue(profile.getBoolean("isExternal"));
        assertEquals("custom", profile.getString("group"));

        JsonObject myData = items.getJsonObject(1);
        // Quotes in labels must survive the round trip (escaped JSON, not broken attribute)
        assertEquals("My \"Data\"", myData.getString("label"));
        assertFalse(myData.getBoolean("isExternal"));
    }

    @Test
    void menuItemsJsonIsEmptyArrayWithoutItems() {
        assertEquals("[]", PlaticaNavbarUtil.toMenuItemsJson(List.of()));
    }

    @Test
    void languagesJsonKeepsOrderAndNormalizesCase() {
        Map<String, String> locales = new LinkedHashMap<>();
        // Same languages PLATICA uses; "EN" checks case normalization
        locales.put("es", "Español");
        locales.put("EN", "English");
        locales.put("ca", "Català");
        locales.put("gl", "Galego");
        locales.put("eu", "Euskara");

        JsonArray languages = JsonUtil.getJsonArray(PlaticaNavbarUtil.toLanguagesJson(locales));
        String[] expected = {"es", "en", "ca", "gl", "eu"};
        assertEquals(expected.length, languages.size());
        for (int i = 0; i < expected.length; i++) {
            assertEquals(expected[i].toUpperCase(), languages.getJsonObject(i).getString("label"));
            assertEquals(expected[i], languages.getJsonObject(i).getString("value"));
        }
    }

    @Test
    @JvmSetting(key = JvmSettings.UI_PLATICA_HIDE_BUILTIN_ROLES, value = "true")
    void hideBuiltinRolesCanBeEnabled() {
        assertTrue(PlaticaNavbarUtil.isHideBuiltinRoles());
    }

    @Test
    @JvmSetting(key = JvmSettings.UI_PLATICA_HIDE_BUILTIN_ROLES, value = "false")
    void hideBuiltinRolesCanBeDisabled() {
        assertFalse(PlaticaNavbarUtil.isHideBuiltinRoles());
    }

    @Test
    void rolesSettingsDefaultToPlaticaBehaviour() {
        // Defaults from META-INF/microprofile-config.properties
        assertTrue(PlaticaNavbarUtil.isHideBuiltinRoles());
        assertTrue(PlaticaNavbarUtil.isHideGlobalGroups());
        assertTrue(PlaticaNavbarUtil.isLockDefaultContributorRole());
        assertEquals("https://platica-web-pre.rediris.es/core-admon/super-admin", PlaticaNavbarUtil.getManageUsersUrl());
        assertTrue(PlaticaNavbarUtil.isManageUsersExternal());
        assertEquals(Optional.of("Admin_PLATICA"), JvmSettings.UI_PLATICA_CREATOR_ROLE_ALIAS.lookupOptional());
    }

    @Test
    @JvmSetting(key = JvmSettings.UI_PLATICA_MANAGE_USERS_URL, value = "")
    @JvmSetting(key = JvmSettings.UI_PLATICA_CREATOR_ROLE_ALIAS, value = "")
    void emptyValuesRestoreDataverseBehaviour() {
        assertEquals("/dashboard-users.xhtml", PlaticaNavbarUtil.getManageUsersUrl());
        assertFalse(PlaticaNavbarUtil.isManageUsersExternal());
        assertTrue(JvmSettings.UI_PLATICA_CREATOR_ROLE_ALIAS.lookupOptional().isEmpty());
    }

    @Test
    @JvmSetting(key = JvmSettings.UI_PLATICA_HIDE_GLOBAL_GROUPS, value = "true")
    void hideGlobalGroupsCanBeEnabled() {
        assertTrue(PlaticaNavbarUtil.isHideGlobalGroups());
    }

    @Test
    @JvmSetting(key = JvmSettings.UI_PLATICA_HIDE_GLOBAL_GROUPS, value = "false")
    void hideGlobalGroupsCanBeDisabled() {
        assertFalse(PlaticaNavbarUtil.isHideGlobalGroups());
    }

    @Test
    void withoutGlobalGroupsKeepsUsersAndExplicitGroupsInOrder() {
        AuthenticatedUser user = new AuthenticatedUser();
        ExplicitGroup kcUsers = new ExplicitGroup(null);
        List<RoleAssignee> found = List.of(user, AuthenticatedUsers.get(), kcUsers, AllUsers.get());

        assertEquals(List.of(user, kcUsers), PlaticaNavbarUtil.withoutGlobalGroups(found));
        assertTrue(PlaticaNavbarUtil.isGlobalGroup(AuthenticatedUsers.get()));
        assertTrue(PlaticaNavbarUtil.isGlobalGroup(AllUsers.get()));
        assertFalse(PlaticaNavbarUtil.isGlobalGroup(kcUsers));
        assertFalse(PlaticaNavbarUtil.isGlobalGroup(user));
    }

    @Test
    @JvmSetting(key = JvmSettings.UI_PLATICA_MANAGE_USERS_URL, value = "   ")
    void blankManageUsersUrlFallsBackToDataverseUsersPage() {
        assertEquals("/dashboard-users.xhtml", PlaticaNavbarUtil.getManageUsersUrl());
        assertFalse(PlaticaNavbarUtil.isManageUsersExternal());
    }

    @Test
    @JvmSetting(key = JvmSettings.UI_PLATICA_MANAGE_USERS_URL, value = " https://web.example.org/core-admon/super-admin ")
    void configuredManageUsersUrlIsUsed() {
        assertEquals("https://web.example.org/core-admon/super-admin", PlaticaNavbarUtil.getManageUsersUrl());
        assertTrue(PlaticaNavbarUtil.isManageUsersExternal());
    }

    @Test
    @JvmSetting(key = JvmSettings.UI_PLATICA_LOCK_DEFAULT_CONTRIBUTOR_ROLE, value = "true")
    void lockDefaultContributorRoleCanBeEnabled() {
        assertTrue(PlaticaNavbarUtil.isLockDefaultContributorRole());
    }

    @Test
    @JvmSetting(key = JvmSettings.UI_PLATICA_LOCK_DEFAULT_CONTRIBUTOR_ROLE, value = "false")
    void lockDefaultContributorRoleCanBeDisabled() {
        assertFalse(PlaticaNavbarUtil.isLockDefaultContributorRole());
    }

    @Test
    void lockedDefaultContributorRoleAlwaysSavesContributor() {
        assertEquals(DataverseRole.EDITOR, PlaticaNavbarUtil.defaultContributorRoleToSave(true, DataverseRole.CURATOR));
        assertEquals(DataverseRole.EDITOR, PlaticaNavbarUtil.defaultContributorRoleToSave(true, DataverseRole.NONE));
        assertEquals(DataverseRole.CURATOR, PlaticaNavbarUtil.defaultContributorRoleToSave(false, DataverseRole.CURATOR));
    }

    @Test
    void withoutBuiltinRolesKeepsOnlyCustomRolesInOrder() {
        Dataverse root = new Dataverse();
        DataverseRole admin = role("admin", null);
        DataverseRole adminPlatica = role("Admin_PLATICA", root);
        DataverseRole contributor = role("contributor", null);
        DataverseRole curadorPlatica = role("Curador_PLATICA", root);
        DataverseRole createdLater = role("Nuevo_Rol", root);

        List<DataverseRole> shown = PlaticaNavbarUtil.withoutBuiltinRoles(
                List.of(admin, adminPlatica, contributor, curadorPlatica, createdLater));

        assertEquals(List.of(adminPlatica, curadorPlatica, createdLater), shown);
        assertTrue(PlaticaNavbarUtil.withoutBuiltinRoles(List.of(admin, contributor)).isEmpty());
    }

    private static DataverseRole role(String alias, Dataverse owner) {
        DataverseRole role = new DataverseRole();
        role.setAlias(alias);
        role.setName(alias);
        role.setOwner(owner);
        return role;
    }

    @Test
    @JvmSetting(key = JvmSettings.UI_LOCALE_COOKIE_NAME, value = "  ")
    void blankLocaleCookieNameFallsBackToDefault() {
        assertEquals(PlaticaNavbarUtil.DEFAULT_LOCALE_COOKIE_NAME, PlaticaNavbarUtil.getLocaleCookieName());
    }
}
