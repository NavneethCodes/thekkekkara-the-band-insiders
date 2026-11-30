package com.thekkekkara.insiders.identity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.zip.CRC32;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.io.ClassPathResource;

class MigrationProfileTests {

    @Test
    void originalV4ChecksumRemainsCompatibleWithExistingDatabases() throws Exception {
        var resource = new ClassPathResource("db/migrations/V4__Create_Band_Members.sql");
        CRC32 checksum = new CRC32();
        try (var stream = resource.getInputStream()) {
            String sql = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            for (String line : sql.split("\\R")) checksum.update(line.getBytes(StandardCharsets.UTF_8));
        }
        assertEquals(-1704273277, (int) checksum.getValue());
        assertTrue(new ClassPathResource("db/migrations/V14__Normalize_Membership_Schema.sql").exists());
    }

    private static final String CORE_LOCATION = "classpath:db/migrations";
    private static final String DEV_LOCATION = "filesystem:src/dev/db/migrations";

    @Test
    void defaultDoesNotLoadDevelopmentFixtures() {
        assertEquals(CORE_LOCATION, migrationLocations());
    }

    @Test
    void productionDoesNotLoadDevelopmentFixtures() {
        assertEquals(CORE_LOCATION, migrationLocations("prod"));
    }

    @Test
    void developmentLoadsBothLocations() {
        assertEquals(CORE_LOCATION + "," + DEV_LOCATION, migrationLocations("dev"));
    }

    @Test
    void productionTakesPrecedenceOverDevelopment() {
        assertEquals(CORE_LOCATION, migrationLocations("prod", "dev"));
        assertEquals(CORE_LOCATION, migrationLocations("dev", "prod"));
    }

    @Test
    void testProfileDoesNotLoadDevelopmentFixtures() {
        assertEquals(CORE_LOCATION, migrationLocations("dev", "test"));
    }

    @Test
    void testFixturesAreOutsidePackagedClasspath() {
        List<String> fixtures = List.of(
                "V5__Insert_Test_bands.sql",
                "V6__Insert_Default_Roles.sql",
                "V7__Create_Test_Users.sql",
                "V8__Insert_Test_Band_Memberships.sql");
        for (String fixture : fixtures) {
            assertTrue(Files.isRegularFile(Path.of("src", "dev", "db", "migrations", fixture)));
            assertFalse(new ClassPathResource("db/migrations/" + fixture).exists());
        }
        assertTrue(new ClassPathResource("db/migrations/V9__Add_platform_admin_flag.sql").exists());
        assertTrue(new ClassPathResource("db/migrations/V10__Create_Platform_Admin_Bootstrap_State.sql").exists());
        assertTrue(new ClassPathResource("db/migrations/V11__Strengthen_Identity_Constraints.sql").exists());
        assertTrue(new ClassPathResource("db/migrations/V12__Add_User_Authentication_Version.sql").exists());
        assertTrue(new ClassPathResource("db/migrations/V13__Create_Identity_Audit_Events.sql").exists());
        assertFalse(new ClassPathResource("com/thekkekkara/insiders/identity/config/PasswordHashRunner.class").exists());
    }

    private String migrationLocations(String... profiles) {
        // Only load configuration, not the application context, database or JWT keys.
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            // An operator's shell may still have prod/dev review environment variables.
            // Test the checked-in profile configuration independently of that shell.
            context.getEnvironment().getPropertySources().remove("systemEnvironment");
            context.getEnvironment().getPropertySources().remove("systemProperties");
            context.getEnvironment().setActiveProfiles(profiles);
            new ConfigDataApplicationContextInitializer().initialize(context);
            return context.getEnvironment().getRequiredProperty("spring.flyway.locations");
        }
    }
}
