package s2mp3.config;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ConfigStoreTest {

    @TempDir
    Path tmp;

    Path home;
    Path file;
    ConfigStore store;

    @BeforeEach
    void setUp() {
        home = tmp.resolve("home");
        file = tmp.resolve("cfg/s2mp3/config.properties");
        store = new ConfigStore(file, home);
    }

    @Test
    void defaultLocationUsesXdgConfigHomeWhenSet() {
        Path location = ConfigStore.defaultLocation(Map.of("XDG_CONFIG_HOME", "/xdg"), Path.of("/home/u"));

        assertEquals(Path.of("/xdg/s2mp3/config.properties"), location);
    }

    @Test
    void defaultLocationFallsBackToDotConfigInHome() {
        Path location = ConfigStore.defaultLocation(Map.of(), Path.of("/home/u"));

        assertEquals(Path.of("/home/u/.config/s2mp3/config.properties"), location);
    }

    @Test
    void loadReturnsEmptyWhenFileDoesNotExist() {
        assertEquals(Optional.empty(), store.load());
    }

    @Test
    void loadReadsAllKeys() throws IOException {
        write("""
                spotify.client-id=abc
                spotify.client-secret=xyz
                library.dir=/musicas
                usb.dir=/run/media/u/PENDRIVE
                """);

        AppConfig config = store.load().orElseThrow();

        assertEquals("abc", config.clientId());
        assertEquals("xyz", config.clientSecret());
        assertEquals(Path.of("/musicas"), config.libraryDir());
        assertEquals(Optional.of(Path.of("/run/media/u/PENDRIVE")), config.usbDir());
    }

    @Test
    void loadUsesDefaultLibraryDirAndNoUsbWhenAbsent() throws IOException {
        write("""
                spotify.client-id=abc
                spotify.client-secret=xyz
                """);

        AppConfig config = store.load().orElseThrow();

        assertEquals(home.resolve("Music/carro"), config.libraryDir());
        assertEquals(Optional.empty(), config.usbDir());
    }

    @Test
    void loadExpandsTildeInPaths() throws IOException {
        write("""
                spotify.client-id=abc
                spotify.client-secret=xyz
                library.dir=~/Musicas
                """);

        assertEquals(home.resolve("Musicas"), store.load().orElseThrow().libraryDir());
    }

    @Test
    void loadFailsListingEveryMissingOrBlankRequiredKey() throws IOException {
        write("""
                spotify.client-id=
                """);

        InvalidConfigException e = assertThrows(InvalidConfigException.class, store::load);

        assertTrue(e.getMessage().contains("spotify.client-id"), e.getMessage());
        assertTrue(e.getMessage().contains("spotify.client-secret"), e.getMessage());
    }

    @Test
    void saveThenLoadRoundTrips() {
        AppConfig original = new AppConfig("abc", "xyz", Path.of("/musicas"), Optional.of(Path.of("/pendrive")));

        store.save(original);

        assertEquals(Optional.of(original), store.load());
    }

    @Test
    void saveRestrictsPermissionsToOwnerBecauseFileHoldsTheSecret() throws IOException {
        store.save(new AppConfig("abc", "xyz", Path.of("/musicas"), Optional.empty()));

        assertEquals(
                Set.of(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE),
                Files.getPosixFilePermissions(file));
    }

    private void write(String content) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, content);
    }
}
